---- MODULE SeveralInOrder ----
\* Quantifiers over several names: the sets are worked out from the left to the right, each once, also for two names. Then the first name is the fastest, and the members come in order.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
P(n, e) == Print(<<n, e>>, e)
A(k) == \A i, j \in P("S", {3, 1, 2}) : PrintT(<<i, j>>) \/ k > 9
B(k) == \E i, j \in P("S", 1..3), l \in P("T", {k, 7}) : PrintT(<<i, j, l>>) /\ i + j + l = 6 + k
C(k) == {<<i, j, k>> : i \in P("S", 1..2), j \in P("T", {5, 4})}
D(k) == \A i, j \in 1..k : P("D", i + j) > 0
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(x), B(x), C(x), D(x)>>
====
