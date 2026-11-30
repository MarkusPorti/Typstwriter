= Mathematics <ch-math>

#set math.equation(numbering: "(1)")

Inline formulas like $a^2 + b^2 = c^2$ sit in the text, while a formula with
spaces after and before the dollar signs is set on its own line:

$ sum_(k=1)^n k = (n(n+1)) / 2 $ <eq-gauss>

@eq-gauss is numbered because of the `set math.equation` rule at the
top of this chapter.

== Symbols and attachments

Greek letters ($alpha, beta, Gamma$), sets ($x in RR, NN subset ZZ$) and arrows
($f: A -> B$, $x arrow.r.long y$, $p => q$) are written by name. Subscripts and
superscripts attach with `_` and `^`:

$ e^(i pi) + 1 = 0 quad "and" quad x_(n+1) = x_n - f(x_n) / (f'(x_n)) $

== Larger structures

$ integral_0^infinity e^(-x^2) dif x = sqrt(pi) / 2 $

$ A = mat(
  1, 2, 3;
  4, 5, 6;
  delim: "[",
) quad arrow(v) = vec(v_1, v_2, v_3) $

$ |x| = cases(
  x & "if" x >= 0,
  -x & "otherwise",
) $

Aligned equations use `&` and line breaks:

$ (a + b)^2 &= (a + b)(a + b) \
  &= a^2 + 2 a b + b^2 $

== Code inside math

Values from scripting can be used in math: with $n = #calc.pow(2, 10)$ the
result is $lr(( n / 2 ))= #(calc.pow(2, 10) / 2)$.
