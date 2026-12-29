---- MODULE NameOfATheorem ----
\* The name of a theorem stands for its formula, here v' > v with the a of D for v. The second evaluator had not looked into it, took D for a definition that never asks for anything in the next state, and gave it the value that x has now. So `up` was FALSE in each step.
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
Inv == up /\ more
====
