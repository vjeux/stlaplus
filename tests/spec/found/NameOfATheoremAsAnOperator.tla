---- MODULE NameOfATheoremAsAnOperator ----
\* An instance with a parameter makes an operator of the name of a theorem: J!Grows. If that one goes along as an argument, `Ask` asks for `q` in the next state, although its text doesn't say so.
\* There must be no other operator here that goes along and asks for the next state, no LAMBDA either: with one of them all definitions that get an operator are left to TLC anyway, and the mistake doesn't show.
EXTENDS Integers
VARIABLES x, up, down
---- MODULE Inner ----
EXTENDS Integers
VARIABLE v
THEOREM Grows == v' > v
====
J(p) == INSTANCE Inner WITH v <- p
Ask(F(_), q) == q >= 0 /\ F(q)
Twice(F(_), q) == Ask(F, q)
E(a) == Ask(J!Grows, a)
E2(a) == LET y == Twice(J!Grows, a + 1) IN y
Init == x = 0 /\ up = TRUE /\ down = TRUE
Next == x < 40 /\ x' = x + 1 /\ up' = (\A i \in 1..2 : E(x)) /\ down' = E2(x)
Inv == up /\ down
====
