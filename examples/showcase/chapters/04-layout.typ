= Layout <ch-layout>

== Figures and tables

@fig-pipeline shows how a document is built, and @tab-features compares a few
features.

#figure(
  image("../assets/diagram.svg", width: 80%),
  caption: [From source to PDF.],
) <fig-pipeline>

#figure(
  table(
    columns: (auto, 1fr, 1fr),
    align: (left, center, center),
    stroke: 0.5pt + luma(200),
    table.header([*Feature*], [*Typst*], [*LaTeX*]),
    [Incremental compilation], [yes], [no],
    [Scripting language], [built in], [macros],
    [Compile time], [milliseconds], [seconds],
  ),
  caption: [Typst and LaTeX at a glance.],
) <tab-features>

== Boxes, grids and shapes

#grid(
  columns: (1fr, 1fr, 1fr),
  gutter: 12pt,
  rect(width: 100%, height: 50pt, radius: 6pt, fill: gradient.linear(aqua, blue))[
    #align(center + horizon, text(fill: white)[Gradient])
  ],
  circle(radius: 25pt, fill: orange.lighten(40%), stroke: orange),
  polygon.regular(vertices: 6, size: 50pt, fill: green.lighten(60%), stroke: green),
)

Inline boxes like #box(fill: yellow.lighten(50%), inset: 2pt)[this one] flow with
the text, and #h(1fr) horizontal space pushes things apart.

#align(right)[Right-aligned text.]

#columns(2, gutter: 16pt)[
  Two columns are useful for short notes. The text flows from the first column
  into the second one when it is long enough, just like in a newspaper.

  #colbreak()

  A column break moves the rest to the next column.
]
