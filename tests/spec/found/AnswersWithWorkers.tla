---- MODULE AnswersWithWorkers ----
\* Four workers ask the same definitions, and the answers get into the states.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
\* workers: 4
F(n, s) == {i \in s : \E j \in s : i + j = n}
G(n) == [i \in 0..3 |-> F(i + n, 0..5)]
H(r) == IF \A i \in 0..1 : \E j \in 0..1 : j >= i THEN r ELSE 0
Asked(z) == IF z > 90 THEN <<>> ELSE <<F(z % 7, 0..5), F(y, {z % 3, 1, 0}), G(z % 5), H([b |-> {z % 4, 1}, a |-> G(1)])>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 80 /\ x' \in {x + 1, x + 2} /\ y' \in 0..2 /\ out' = Asked(x)
====
