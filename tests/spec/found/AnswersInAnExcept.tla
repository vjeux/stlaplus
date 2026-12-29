---- MODULE AnswersInAnExcept ----
\* With @, in a LET and in sets.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
Loop(n) == \A i \in 0..n : \E j \in 0..3 : j >= 0
F(n, m) == Cardinality({i \in 0..n : \E j \in 0..m : i = j})
Asked(z) == IF z > 90 THEN <<>> ELSE <<[<<1, 2, 3>> EXCEPT ![1] = F(@, 2), ![2] = F(@, @), ![3] = F(3, @ - 1)], LET a == F(2, 2) b == F(a, a) IN <<a, b, F(b, a)>>, {F(i, j) : i \in 0..2, j \in 0..2}, [i \in 1..3 |-> F(i, i + 1)]>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ y' = 1 - y /\ out' = Asked(x)
====
