# TXT-14: unknown and malformed icon tokens

A well-formed token with a name the set does not contain is dropped (its surrounding spaces stay). Names are lower-case and case-sensitive. Tokens that do not match the pattern are left as literal text. `docs/spec/openiconic.md` section 6.
