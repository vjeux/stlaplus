---- MODULE AnswersThatSortAnArgument ----
\* A definition goes through its argument, which sorts it. That also counts if the answer is known.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(s) == Cardinality({i \in s : \E j \in s : j > i})
S(s, b) == <<F(s), IF b THEN "a" \in s ELSE 0>>
Asked(z) == IF z > 90 THEN <<>> ELSE <<S({3, 1}, FALSE), S({3, 1}, FALSE), IF z = 1 THEN S({3, 1}, TRUE) ELSE 0>>
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = Asked(x)
====
