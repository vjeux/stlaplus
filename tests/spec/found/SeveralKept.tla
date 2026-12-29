---- MODULE SeveralKept ----
\* Filters over tuples and quantifiers over sets that TLC keeps as they were written.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
P(n, e) == Print(<<n, e>>, e)
A(k) == {<<i, j>> \in (Nat \X {k}) : i < 2}
B(k) == <<1, k>> \in A(k)
C(k) == {<<i, j>> \in [1..2 -> {k, 1}] : i < j}
D(k) == \A i, j \in [1..2 -> {k, 1}] : i[1] + j[2] >= 0
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<B(x), B(x + 1), C(x), D(x)>>
====
