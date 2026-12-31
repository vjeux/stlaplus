---- MODULE ArgumentThatFailsUnasked ----
\* Nobody asks for the second argument, nor for the second name of the LET, until x is 3. Then the error is the one of the place that asks.
EXTENDS Integers, Sequences
VARIABLES x, up
D(a, b) == IF a < 3 THEN a ELSE b
E(a, b) == LET p == a + 1  q == Head(b) IN IF p < 3 THEN p ELSE q
F(a, r) == IF a > 5 THEN r.no ELSE a
Init == x = 0 /\ up = 0
Next == x < 6 /\ x' = x + 1 /\ up' = D(x, <<1, 2>>[x + 1]) + E(x, <<>>) + F(x, [yes |-> 1])
====
