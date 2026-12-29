---- MODULE AnswersInside ----
\* Definitions that use themselves, and come to the same questions on the way.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
RECURSIVE Sum(_)
Sum(s) == IF s = {} THEN 0 ELSE LET m == CHOOSE m \in s : TRUE IN m + Sum(s \ {m})
RECURSIVE All(_)
All(s) == IF s = {} THEN {{}} ELSE LET m == CHOOSE m \in s : \A o \in s : m <= o IN All(s \ {m}) \cup {{m} \cup r : r \in All(s \ {m})}
RECURSIVE Up(_, _)
Up(n, k) == IF n = 0 THEN k ELSE Up(n - 1, k + 1) + Up(n - 1, k)
Asked(z) == IF z > 90 THEN <<>> ELSE <<Sum({1, 2, 4}), Sum({2, 4}), Sum({}), Sum({4}), Sum({z, 1, 9}), All({1, 2, 3}), All({2, 3}), All({}), All({z, 5}), Up(6, 0), Up(3, z), Up(0, 1), Up(1, 1)>>
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = Asked(x)
====
