#import "../template.typ": accent, note

= Scripting <ch-scripting>

Everything after a `#` is code. Code can compute content, define functions and
change how elements look.

== Variables and functions

#let name = "Typst"
#let year = 2023
#let greet(who, punctuation: "!") = [Hello, #who#punctuation]

#greet(name) #greet("world", punctuation: "?") It was released in #year, which is
#(datetime.today().year() - year) years before today's build of this document.

#let square = x => x * x
#let numbers = range(1, 6)

The squares of #numbers.map(str).join(", ") are
#numbers.map(square).map(str).join(", ").

== Collections and control flow

#let languages = (
  (name: "Typst", year: 2023, compiled: true),
  (name: "LaTeX", year: 1984, compiled: true),
  (name: "Markdown", year: 2004, compiled: false),
)

#for lang in languages [
  - *#lang.name* (#lang.year)#if lang.compiled [, compiled] else [, rendered]
]

#let count = 0
#while count < 3 {
  count += 1
}
The loop ran #count times, and the longest name is
#languages.sorted(key: l => l.name.len()).last().name.

== Set and show rules

#[
  #set text(fill: accent)
  #show "Typst": it => strong(it)
  Inside this block, text is colored and every Typst is strong.
]

#show heading.where(level: 3): set text(style: "italic")

=== A styled heading

#context [
  This is page #counter(page).display() of #counter(page).final().first(), and the
  current heading is “#query(selector(heading).before(here())).last().body”.
]

#note(kind: "success")[
  Rules apply until the end of the surrounding block or file.
]
