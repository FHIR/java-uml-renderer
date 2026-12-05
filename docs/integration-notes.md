# Integration notes

Points to raise when the owners socialise the renderer with the `org.hl7.fhir.core` and `fhir-ig-publisher`
committers (D14). Integration is not done in this repository. Each entry names the decision that holds the detail.

## Output that consumers should know about

- **Icons are `<image>` elements with SVG `data:` URIs.** This covers material icons, sprites and Open Iconic
  wherever they are drawn as images. Each `href` is `data:image/svg+xml;base64,…` holding a single-path,
  single-fill SVG. The oracle also writes `<image>` elements with `data:` URIs (PNG), so this is not new for
  consumers.
  - Our own output check (decision 1355) accepts only that exact template and rejects any other `data:` URI,
    script or external reference.
  - An HTML sanitiser downstream of the publisher that strips `<image>` elements or `data:` hrefs would drop the
    icons. Boxes and text would survive.
  - The publisher's SVG handling should be checked before switching. Recorded by owner decision 1370.
