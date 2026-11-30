#import "../template.typ": note, key

= Markup <ch-markup>

Typst documents are mostly *plain text with a little markup*. This chapter shows
the markup elements; the following chapters cover math (@ch-math), scripting
(@ch-scripting) and layout (@ch-layout). Typst itself is described in detail in @madje2022, and its ancestor in
@knuth1984.

== Text formatting

Text can be *strong*, _emphasized_ or *_both_*. Inline `raw text` keeps its
spacing, a #link("https://typst.app")[link] points elsewhere, and plain URLs such
as https://typst.app/docs are recognized as well. Characters with a meaning can
be escaped: \#, \*, \_ and \$. A backslash at the end of a line forces a break \
like here.

Shorthands produce typographic characters: an en dash -- an em dash --- an
ellipsis ... and a non-breaking~space. "Quotes" are 'smart', too.#footnote[Footnotes
are numbered automatically.]

// A line comment is not part of the output.
/* Block comments
   can span several lines. */

== Lists

- Bullet lists use a dash.
  - They can be nested
  - by indenting.
- Numbered lists use a plus:
  + First
  + Second
  + Third

1. Explicit numbers work as well.
2. They continue from here.

/ Term: A description list pairs a term
  with its explanation.
/ Markup: Lightweight syntax for common elements.

== Code blocks

Press #key[Ctrl] + #key[S] to save. A block of code keeps its syntax highlighting:

```python
def fibonacci(n: int) -> int:
    return n if n < 2 else fibonacci(n - 1) + fibonacci(n - 2)
```

#note(title: "Tip")[
  Put the caret anywhere in this chapter: the preview scrolls along.
]

#quote(block: true, attribution: [Donald Knuth])[
  Beware of bugs in the above code; I have only proved it correct, not tried it.
]
