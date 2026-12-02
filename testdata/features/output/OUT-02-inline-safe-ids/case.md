# OUT-02 Safe to inline: unique ids per image

Hand-written expectations, no oracle output (see OUT-01 `case.md`). The same display list is written
twice with id prefixes `a-` and `b-`, as the publisher would when inlining two images in one page. The
test asserts that the two files share no `id`, and that neither contains an XML declaration or DOCTYPE.
The writer applies the prefix to every `id` it writes; gradient and filter ids (OUT-07, M3) will go
through the same prefix.
