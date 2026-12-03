# TXT-15 bdat stereotype colour

Not a sprite probe. The five `hl7-eu/xshare-ips-plus` `bdat*` corpus files fail T1 only because
`rectangle "Business" as bus <<this >>#Business` loses its fill in our output (the oracle fills `#FFC`).
This case isolates the colour-after-stereotype forms for the description implementer (CMP-16).
See docs/spec/sprites.md section 8.
