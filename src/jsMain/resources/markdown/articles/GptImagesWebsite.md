---
nav-title: GPT Images
title: Building GPT Images (gpt-images.ayfri.com)
description: How and why I built a SvelteKit client for OpenAI image generation, how its storage and pricing evolved, why the video page is gone, and what the project taught me.
keywords: svelte, sveltekit, openai, gpt-image, images api, opfs, indexeddb, cloudflare, side project, typescript, ai image generation, sveltekit ai app, openai api tutorial
date-created: 2026-05-01
date-modified: 2026-12-04
root: .layouts.ArticleLayout
image: /images/articles/gpt-images-website.webp
routeOverride: /articles/gpt-images-website/index
---

[GPT Images](https://gpt-images.ayfri.com) is a small site I use to generate and browse images with OpenAI's APIs. It also had a video page until OpenAI shut the Videos API down. Source is on GitHub: [Ayfri/GPT-Images](https://github.com/Ayfri/GPT-Images), with the [main branch](https://github.com/Ayfri/GPT-Images/tree/main) and [full history](https://github.com/Ayfri/GPT-Images/commits/main) (154 commits at the time of writing). This post covers why I built it, how it works, how the repo grew, and what I took away from it.

## What it is and why it exists

I wasn't trying to compete with full design suites. I wanted a **quick personal panel** for image generation: pick a model and size, write a prompt, see history, get a cost, and iterate without leaving the browser. Shipping it at [gpt-images.ayfri.com](https://gpt-images.ayfri.com) made it easy to share and to use myself on random devices.

[![GPT Images, the prompt form, the image history and the pricing tables](/images/gpt-images/gallery.avif)](https://gpt-images.ayfri.com)

A few choices fall out of that:

- **No server-side API key.** The key stays in **your** browser, in `localStorage`, and the app sends requests to OpenAI straight from the client. Hosting stays boring and I never store other people's keys. The flip side is the usual client-side warning: if someone gets into DevTools or you're on a shared machine, a leaked key is on you, so treat it like any other secret that can leave the machine.
- **Metadata in IndexedDB, files elsewhere.** Generated media gets big fast. Huge `data:` strings in IndexedDB work until they don't. The files moved to [OPFS](https://developer.mozilla.org/en-US/docs/Web/API/File_System_API/Origin_private_file_system) (Origin Private File System) with the structured fields still in IndexedDB, plus **versioned migrations** so upgrades don't wipe galleries. The glue is in [`opfsStore.ts`](https://github.com/Ayfri/GPT-Images/blob/main/src/lib/db/opfsStore.ts), [`migrations.ts`](https://github.com/Ayfri/GPT-Images/blob/main/src/lib/db/migrations.ts), and [`imageStore.ts`](https://github.com/Ayfri/GPT-Images/blob/main/src/lib/db/imageStore.ts).
- **Pricing you can trust in the UI.** List prices move, and the newest models are billed by image output tokens instead of a flat price per image. The app keeps explicit tables and helpers in [`types/image.ts`](https://github.com/Ayfri/GPT-Images/blob/main/src/lib/types/image.ts) so the stats area stays useful instead of pretty but wrong. When OpenAI updates numbers, that's still the first file I touch.

## Stack and deployment

| Part | Choice |
|------|--------|
| Framework | SvelteKit 3 with Svelte 5, TypeScript |
| Styling | [Tailwind 4](https://tailwindcss.com/) through `@tailwindcss/vite` |
| Build | Vite, with Bun as package manager and runtime |
| Icons | [Lucide](https://lucide.dev/) through [`@lucide/svelte`](https://www.npmjs.com/package/@lucide/svelte) |
| Storage | IndexedDB (`idb`) for rows, OPFS for files |
| Hosting | Cloudflare Workers through [`@sveltejs/adapter-cloudflare`](https://svelte.dev/docs/kit/adapter-cloudflare), [`wrangler.jsonc`](https://github.com/Ayfri/GPT-Images/blob/main/wrangler.jsonc) in the repo |

The single page is prerendered to a static `index.html` that the Worker serves as an asset, so there is no server code on the hot path. A service worker caches the app shell, which makes the site installable and openable offline (the OpenAI requests are never cached).

I switched package managers from **pnpm** to **bun** ([`package.json`](https://github.com/Ayfri/GPT-Images/blob/main/package.json)) mostly for speed and cleaner lockfiles on my machine. A lot of commits are routine dependency bumps; some came from Dependabot, e.g. [PR #4](https://github.com/Ayfri/GPT-Images/pull/4) (Kit) and [PR #5](https://github.com/Ayfri/GPT-Images/pull/5) (Svelte).

## How generation works (images)

The flow is a straight line, close to OpenAI's [Images API](https://platform.openai.com/docs/api-reference/images) and their [image generation guide](https://platform.openai.com/docs/guides/image-generation):

![API key field, browser only](/images/gpt-images/api-key-box.avif)

1. You paste an API key. It persists in **localStorage** through a tiny runes class ([`apiKey.svelte.ts`](https://github.com/Ayfri/GPT-Images/blob/main/src/lib/stores/apiKey.svelte.ts)) so you don't have to retype it every visit.
2. **`ImageGenerator`** ([component](https://github.com/Ayfri/GPT-Images/blob/main/src/lib/components/ImageGenerator.svelte)) picks **generate** vs **edit** from context: no reference image means generation, attachments (and an optional **mask** for inpaint-style work) mean edit. It maps the form fields to API parameters: quality, size, `background`, `moderation`, `output_format`, compression, and the options each model supports.
3. **`openai.ts`** ([service](https://github.com/Ayfri/GPT-Images/blob/main/src/lib/services/openai.ts)) sends the request with plain `fetch` to `/v1/images/generations` or `/v1/images/edits`, reads the base64 images and the `usage` block, and turns errors into something readable. The `openai` package is only a dev dependency for its types, so no SDK ships at runtime (dropping it saved 81 KB gzipped, the figure from the commit message).
4. **`gallery.add`** turns the base64 into blobs, computes the real cost from the usage, writes the files to OPFS and one row per image to IndexedDB (prompt, timestamps, model, quality, size, format, cost, ...). Reads build a **`blob:` URL** for the grid and the viewer, so giant strings never go through memory on every scroll.

![From the browser to OpenAI and back, then into IndexedDB and two OPFS folders](/images/gpt-images/storage.svg)

The request itself is small. This is the core of `openai.ts`, minus the error handling:

```ts
const res = await fetch(`https://api.openai.com/v1/images/${endpoint}`, {
	method: 'POST',
	headers: { Authorization: `Bearer ${apiKey}`, ...(!isForm && { 'Content-Type': 'application/json' }) },
	body: isForm ? body : JSON.stringify(body)
});
const json: ImagesResponse = await res.json();
const images = json.data.map((item) => item.b64_json);
```

Edits send a `FormData` (reference images and mask as files), generations send JSON. The SDK's automatic retries on 429 and 5xx are not reproduced: a failed request shows its error right away.

The advanced block (output format, compression, moderation, background) sits behind an accordion so the default screen stays quiet, but you can still mirror most API tutorials field by field.

**Prompt length** is capped in the UI at 32,000 characters (`GPT_IMAGE_MODEL_PROMPT_MAX_CHARS` in [`types/image.ts`](https://github.com/Ayfri/GPT-Images/blob/main/src/lib/types/image.ts)) so you get a warning before the API says no. That landed in [`4c76737`](https://github.com/Ayfri/GPT-Images/commit/4c76737).

## Models

The site offers the current GPT Image models, and `MODEL_SUPPORT` in `types/image.ts` says which options each one takes:

| Model | Quality tiers | Extras |
|-------|---------------|--------|
| `gpt-image-2` | low, medium, high | |
| `gpt-image-2.5-flare`, `gpt-image-2.5-sunburst` | low to high, plus xhigh and max | Markup-guided edits |
| `gpt-image-2.6-flare`, `gpt-image-2.6-sunburst` | same as 2.5 | Markup edits, a complexity setting, animated GIF and SVG output |

Flare is the fast one, Sunburst the one OpenAI recommends for detailed work and precise edits ([image generation guide](https://developers.openai.com/api/docs/guides/image-generation)). The default in the app is 2.6 Flare.

The older models are gone from the picker because OpenAI retired them: `gpt-image-1` on 2026-10-23, `gpt-image-1-mini` and `gpt-image-1.5` on 2026-12-01 ([deprecations page](https://developers.openai.com/api/docs/deprecations)). The app keeps their names and price tables so the old gallery entries still show a model and a cost.

Two output formats are worth a note. A GIF is 2 to 16 frames in a 512 or 768 square, because the frames are packed into one sprite sheet that has to fit the size limits. An SVG is written by a text model and the app sanitizes it before storing it. Both only work without reference images.

## Videos

The first version had a `/videos` page on top of the Videos API: enqueue a job, poll, store the result with the same OPFS and IndexedDB split as images. OpenAI shut the Videos API down on 2026-09-24 with no one-to-one replacement, so I removed the page in [`9f8fcfe`](https://github.com/Ayfri/GPT-Images/commit/9f8fcfe).

The removal is itself a migration: the second entry of the versioned list deletes the old video database, its OPFS folder and its `localStorage` keys, so nobody keeps orphaned gigabytes. It's the same machinery that moved images out of IndexedDB in the first place.

## Usage stats and pricing

**`UsageStats`** ([`UsageStats.svelte`](https://github.com/Ayfri/GPT-Images/blob/main/src/lib/components/UsageStats.svelte)) rolls up what's already on disk: images generated, total spent, and a table of estimated prices per model.

Pricing is where the product and the invoice disagree. The product feels like "pick a size", but `gpt-image-2` and later are billed by tokens, and OpenAI only publishes a per-image table for three sizes. So `types/image.ts` works in layers:

1. Exact per-image prices for the three published sizes (1024x1024, 1024x1536, 1536x1024) where OpenAI lists them.
2. For other sizes and for GPT Image 2.6, which has no published table, an estimate from the image output tokens of a 1024x1024 render at $30 per million, scaled by the square root of the pixel ratio inside the nearest aspect bucket. I measured the 2.6 token counts on the live API on 2026-11-05.
3. Once an image is generated, the **real cost** replaces the estimate. The API returns a `usage` block with text, image and output tokens, and the app prices it at $5 per million text input tokens, $8 per million image input tokens and $30 per million image output tokens. Older records, made before this existed, keep their estimate.

Image prices are the numbers in the usage guide for `gpt-image-2`: $0.006, $0.053 and $0.211 for a low, medium and high 1024x1024 image ([image generation guide](https://developers.openai.com/api/docs/guides/image-generation)).

## Interface evolution

The gallery grew from a grid of cards into a small library manager. You can group images into **libraries** (an image can sit in several), group by date, prompt, model, library, format, quality or size, search the prompts, and sort by date, price and more. Each group shows its image count and total cost. The viewer, a native `<dialog>`, got wheel, click, drag and pinch zoom, and the original decodes behind the thumbnail while the neighbours preload.

[Thumbnails](https://github.com/Ayfri/GPT-Images/commit/177def3) were the biggest change for scrolling. A 4K PNG is a heavy decode for a card that shows 300 pixels, so the app builds a 640 px WebP in the background, keeps it in OPFS and shows the original until it exists. A build takes 100 to 200 ms per image in Chrome 157 (measured by the code comment, on 1 to 3K PNGs). The app also asks the browser for **persistent storage** after the first save, so it can't evict images you paid for.

The edit side got a **markup** tool: draw on the first reference image to guide an edit, available on GPT Image 2.5 and 2.6. It can't be combined with a mask.

Before that I had separate image and video grids. Folding them into one `MediaGrid` in [`aa4808b`](https://github.com/Ayfri/GPT-Images/commit/aa4808b) stopped fixes from only landing on one side, and when the video page went away `MediaCard` was merged into `ImageCard`.

## Evolution in Git history (what actually happened)

If you've shipped a small API client before, the commit story will feel familiar. None of this was a master plan on day one. Here is a rough timeline against the [full log](https://github.com/Ayfri/GPT-Images/commits/main):

| Date | What landed |
|------|-------------|
| 2025-04-24 | First commit [`c17314d`](https://github.com/Ayfri/GPT-Images/commit/c17314d), then [real generation and storage](https://github.com/Ayfri/GPT-Images/commit/9a2822d) the same day, [SEO and Open Graph](https://github.com/Ayfri/GPT-Images/commit/a22791a), [`robots.txt`](https://github.com/Ayfri/GPT-Images/commit/aa820d3) and the [Cloudflare adapter](https://github.com/Ayfri/GPT-Images/commit/c0e0e38) |
| 2025-07-17 | [Editing with uploads](https://github.com/Ayfri/GPT-Images/commit/20ab484), [masks and backgrounds](https://github.com/Ayfri/GPT-Images/commit/a0d9f67), [infinite scroll](https://github.com/Ayfri/GPT-Images/commit/fcc579c) |
| 2025-07-22 | [localStorage for the form options](https://github.com/Ayfri/GPT-Images/commit/1fd7e8b), [GitHub link in the header](https://github.com/Ayfri/GPT-Images/commit/677ca28) |
| 2025-10-06 | [Tailwind 4](https://github.com/Ayfri/GPT-Images/commit/2d908f9), [model selection and multi-model pricing](https://github.com/Ayfri/GPT-Images/commit/3f3f849), [video with Sora 2](https://github.com/Ayfri/GPT-Images/commit/66e1adf) |
| 2025-12-16 | [Svelte 5 and runes](https://github.com/Ayfri/GPT-Images/commit/60e085c), [migration follow-up](https://github.com/Ayfri/GPT-Images/commit/04da284), [GPT Image 1.5](https://github.com/Ayfri/GPT-Images/commit/8371724) |
| 2026-03-02 | [One panel for generate and edit](https://github.com/Ayfri/GPT-Images/commit/e0f7f5a) with paste support, [a full UI revamp](https://github.com/Ayfri/GPT-Images/commit/561689c) |
| 2026-03-11 | [pnpm to bun](https://github.com/Ayfri/GPT-Images/commit/26a6ecc), [OPFS helpers](https://github.com/Ayfri/GPT-Images/commit/19f25ac), a [versioned migration engine](https://github.com/Ayfri/GPT-Images/commit/784b990), [object URL caching](https://github.com/Ayfri/GPT-Images/commit/82f633d) |
| 2026-04-21 | [GPT Image 2 options and pricing](https://github.com/Ayfri/GPT-Images/commit/9d64919) through [PR #10](https://github.com/Ayfri/GPT-Images/pull/10) |
| 2026-04-27 | [`MediaGrid` and `MediaLightbox`](https://github.com/Ayfri/GPT-Images/commit/aa4808b), prompt length check |
| 2026-09-09 | GPT Image 2.5 Flare and Sunburst, with the xhigh and max tiers |
| 2026-11-05 | GPT Image 2.6, SvelteKit 3, `fetch` instead of the SDK, prerendering, PWA, libraries, markup edits, video removal |
| 2026-11-07 | WebP thumbnails in OPFS, viewer preloading, persistent storage |

That's the point where it stopped being "fine on my laptop" and started being "won't murder IndexedDB once the gallery is real": the OPFS and migration commits of March 2026 came almost in the same breath. When OpenAI shipped something new, the app either adopted it or said "not here" with a reason.

## What I learned

- **Client-only keys are a real product choice.** They keep ops simple and keys with the user, but the docs have to spell the threat model so nobody thinks the site is a vault.
- **Browser storage isn't one blob store.** IndexedDB is great for structured rows and indexes. **OPFS** fits big binaries you **read back** a lot. A small migration runner earns its keep the first time you change that split, and again when a whole feature (videos) has to disappear without asking people to nuke site data.
- **For paid APIs, bad price estimates are a UX bug.** If the app lies, people blame the app. Storing the real cost from the `usage` block, and keeping the estimates next to the types, keeps the UI and the math aligned.
- **A vendor SDK is optional for a thin client.** Two endpoints did not need 81 KB of gzipped code, and keeping the SDK as a types-only dev dependency still gives autocomplete.
- **Svelte 5 runes fit this UI shape.** Derived values like `mode`, `MODEL_SUPPORT` lookups, and component methods for "edit this again" flows meant less glue than the older "put everything in stores" style.
- **Wait on shared abstractions.** Separate grids were fine until the behaviors matched; only then was one grid worth the churn. Git history makes that order obvious.
- **A vendor can pull a feature.** The video page lived for about a year (2025-10-06 to 2026-11-05). Keeping it in its own route and its own database made it cheap to delete.

## Conclusion

[GPT Images](https://gpt-images.ayfri.com) stayed fun to work on because three things keep moving under it: **OpenAI's surface area** (models, token pricing, retired APIs), **what browsers can do** (OPFS, IndexedDB limits, persistent storage), and **framework releases** (Svelte 5, SvelteKit 3, Tailwind 4). The [repo](https://github.com/Ayfri/GPT-Images) isn't a mini SaaS. It's something I actually use, plus a reference layout for small SvelteKit clients: thin routes, pricing next to types, storage you can migrate, commits that read like a log of API changes.

If you open the site, assume **bring your own key**, and treat the code as support for the official docs, not a replacement for them. The interesting bits are the sharp edges: [**migrations**](https://github.com/Ayfri/GPT-Images/blob/main/src/lib/db/migrations.ts), [**OPFS**](https://github.com/Ayfri/GPT-Images/blob/main/src/lib/db/opfsStore.ts), [**pricing tables**](https://github.com/Ayfri/GPT-Images/blob/main/src/lib/types/image.ts), and **`openai.ts`** as the single place that talks to OpenAI.

If you ship a client-only tool that lasts, version your data and own your pricing copy as seriously as you own the visuals.
