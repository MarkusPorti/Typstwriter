// Page layout, typography and small helpers shared by all chapters.

#let accent = rgb("#239dad")
#let muted = luma(110)

/// A highlighted box for remarks. `kind` picks the color.
#let note(body, kind: "info", title: none) = {
  let colors = (info: accent, warning: orange, success: green.darken(20%))
  let color = colors.at(kind, default: accent)
  block(
    width: 100%,
    inset: (x: 12pt, y: 10pt),
    radius: 4pt,
    stroke: (left: 3pt + color),
    fill: color.lighten(90%),
  )[
    #if title != none [*#title* \ ]
    #body
  ]
}

/// Keyboard keys like #key[Ctrl] + #key[S].
#let key(name) = box(
  inset: (x: 3pt, y: 1pt),
  outset: (y: 2pt),
  radius: 2pt,
  stroke: 0.5pt + muted,
  text(size: 0.85em, font: "DejaVu Sans Mono", name),
)

/// The document template: `#show: project.with(title: ..., authors: ...)`.
#let project(title: "", subtitle: none, authors: (), date: datetime.today(), body) = {
  set document(title: title, author: authors)
  set page(
    paper: "a4",
    margin: (x: 2.5cm, y: 2.8cm),
    numbering: "1",
    header: context {
      if counter(page).get().first() > 1 [
        #set text(size: 9pt, fill: muted)
        #title #h(1fr) #authors.join(", ")
      ]
    },
  )
  set text(font: "Libertinus Serif", size: 11pt, lang: "en")
  set par(justify: true, leading: 0.65em)
  set heading(numbering: "1.1")
  show heading.where(level: 1): it => {
    pagebreak(weak: true)
    set text(fill: accent, size: 1.4em)
    block(below: 1em, it)
  }
  show link: underline
  show raw.where(block: true): block.with(fill: luma(245), inset: 8pt, radius: 4pt, width: 100%)

  // Title page
  align(center + horizon)[
    #text(size: 2.4em, weight: "bold", fill: accent, title)
    #if subtitle != none {
      v(0.4em)
      text(size: 1.3em, subtitle)
    }
    #v(2em)
    #authors.join(" · ") \
    #date.display("[day]. [month repr:long] [year]")
  ]
  pagebreak()

  body
}
