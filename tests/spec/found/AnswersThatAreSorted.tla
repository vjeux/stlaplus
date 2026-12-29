---- MODULE AnswersThatAreSorted ----
\* The same for a set that somebody sorts.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(n) == {IF i = 0 THEN n ELSE IF \E j \in 0..1 : j > 0 THEN 0 ELSE 5 : i \in 0..1}
L(n) == <<F(n) = {0, 3}, F(n) = {0, 3}>>
Asked(z) == IF z > 90 THEN <<>> ELSE <<L(3), IF z = 1 THEN "a" \in F(3) ELSE 0>>
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = Asked(x)
====
