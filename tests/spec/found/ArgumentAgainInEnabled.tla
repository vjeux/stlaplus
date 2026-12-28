---- MODULE ArgumentAgainInEnabled ----
\* ENABLED makes a next state of its own. So TLC works `x` out again there, and n has no value yet: that is an error, also if somebody has asked for `x` before.
EXTENDS Integers
VARIABLE n
D(x) == x >= 0 /\ ENABLED (n' = x)
Init == n = 0
Next == n < 3 /\ n' = n + 1
Prop == [][D(n')]_n
====
