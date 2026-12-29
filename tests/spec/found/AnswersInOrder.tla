---- MODULE AnswersInOrder ----
\* The answer is the argument itself, which one has sorted and the other one hasn't: the text of an error shows it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(s) == IF (\A i \in 0..1 : \E j \in 0..1 : j >= i) THEN s ELSE {}
S(s) == IF s = {1, 3} THEN <<F(s), F(s)>> ELSE 0
Asked(z) == IF z > 90 THEN <<>> ELSE <<S({3, 1}), F({1, 3}) = {3, 1}, IF z = 1 THEN "a" \in F({1, 3}) ELSE 0>>
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = Asked(x)
====
