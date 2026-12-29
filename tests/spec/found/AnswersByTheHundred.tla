---- MODULE AnswersByTheHundred ----
\* More questions than there are places in the beginning.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(n) == Cardinality({i \in 0..9 : \E j \in 0..1 : i + j = n % 10}) + n
RECURSIVE Sum(_, _)
Sum(k, n) == IF k = 0 THEN 0 ELSE F(k + n) + F(k + n) + F(k) + Sum(k - 1, n)
Asked(z) == IF z > 90 THEN <<>> ELSE <<Sum(700, z * 100), Sum(700, z * 100), Sum(900, 0)>>
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = Asked(x)
====
