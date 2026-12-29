---- MODULE AnswersThatAreListed ----
\* The first one who asks lists the answer; for the next one it is a set without a list again. Whether a value can be compared with the members shows it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(n) == {s \in SUBSET (0..n) : \E j \in 0..1 : \E k \in s : k + j = 1}
L(n) == Cardinality(F(n)) + Cardinality(F(n))
Asked(z) == IF z > 90 THEN <<>> ELSE <<L(1), F(1) = {{0}}, IF z = 1 THEN "a" \in F(1) ELSE 0>>
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = Asked(x)
====
