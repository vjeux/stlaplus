---- MODULE AnswersThatWarn ----
\* An EXCEPT warns each time. TLC prints its very first warning once more, so it shows whether it came again.
\* warnings
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(n) == [[i \in 0..n |-> Cardinality({j \in 0..n : \E k \in 0..1 : j > k})] EXCEPT ![n + 5] = 1]
Asked(z) == IF z > 90 THEN <<>> ELSE <<F(1), F(1)>>
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = Asked(x)
====
