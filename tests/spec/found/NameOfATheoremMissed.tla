---- MODULE NameOfATheoremMissed ----
\* The same the other way around: the step breaks the invariant, and the run ended without an error.
EXTENDS Integers
VARIABLES x, up, more
---- MODULE Inner ----
EXTENDS Integers
VARIABLE v
THEOREM Grows == v' > v
====
J(p) == INSTANCE Inner WITH v <- p
D(a) == a >= 0 /\ J(a)!Grows
W(c) == c > 0 /\ D(x)
Ask(F(_), q) == q >= 0 /\ F(q)
E(a) == LET y == Ask(J!Grows, a) IN y
V(c) == c > 0 /\ \A i \in 1..c : E(x + 1)
Init == x = 0 /\ up = TRUE /\ more = TRUE
Next == x < 5 /\ x' = x + 1 /\ up' = W(1) /\ more' = V(2)
Inv == ~(up /\ more) \/ x = 0
====
