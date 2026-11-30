// Typstwriter showcase: a small document that uses most of Typst's syntax.
// Open it in the IDE, set it as the main file (right-click > Set as Typst Main File),
// and use it to check highlighting, the preview and the export.

#import "template.typ": project, note, key

#show: project.with(
  title: "Typstwriter Showcase",
  subtitle: "Markup, math, scripting and layout in one document",
  authors: ("Ada Lovelace", "Alan Turing"),
  date: datetime(year: 2026, month: 12, day: 1),
)

#outline(indent: auto)

#include "chapters/01-markup.typ"
#include "chapters/02-math.typ"
#include "chapters/03-scripting.typ"
#include "chapters/04-layout.typ"

#bibliography("refs.yml", title: "References")
