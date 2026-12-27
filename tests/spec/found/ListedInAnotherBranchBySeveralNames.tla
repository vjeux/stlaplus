---- MODULE ListedInAnotherBranchBySeveralNames ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2, m3
VARIABLES n, o
Id(z9) == z9
Pair(z8, z9) == <<z8, z9>>
Init == n = 0 /\ o = 0
Next == n < 11 /\ n' = n + 1 /\ (LET f == [a, b \in {} |-> 1] IN (o' = 1 /\ (TRUE => (f = <<>>))) \/ (o' = 2 /\ (n > 6 => (Tail(<<1>> \o (<<<<f>>>>[1][1])) = <<>>))))
====
