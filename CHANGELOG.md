![PrimeBox Pro](https://raw.githubusercontent.com/opencraft-01/Prime-Box-Pro/main/docs/primebox_logo.png)

### What's New in PrimeBox Pro v2.0.51

**Faster Downloads**
- Parallel byte-range downloads: large files are split into 8 MB chunks and fetched over several connections at once.
- Adaptive concurrency: starts at 2 connections and climbs only while each extra connection actually improves speed.
- Per-host cooldown: when a source answers 429 or 503, every worker for that host waits for the server's Retry-After instead of hammering it.
- Global connection budget: at most 24 download requests in flight across the app, so one movie cannot starve the queue.

**Resume That Survives Days**
- The download session is now keyed on the media, not on the link, so an expired signed URL no longer wipes half-finished chunks.
- An expired link is refreshed once and the download carries on from the same chunks.
- HLS downloads resume by byte count, and the percentage now reflects real bytes instead of segment counts.

**Clearer Progress**
- The download line shows speed plus time remaining, for example `12.4 MB/s • 4m 20s left`.
- Each finished download logs a `DownloadBench` line with real bytes, seconds and MB/s.

**Safety**
- Files are never assembled from two different versions: an ETag or Last-Modified change stops the merge.
- A new setting forces the single-connection path if parallel mode misbehaves on a particular source.

**App**
- The update popup now shows this full changelog instead of a version number.
- PrimeBox Pro branding throughout, including the splash and the home top bar.
