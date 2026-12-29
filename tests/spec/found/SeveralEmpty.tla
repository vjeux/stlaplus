---- MODULE SeveralEmpty ----
\* An empty set among several: TLC works out all of the sets before it looks for members, and no body.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
P(n, e) == Print(<<n, e>>, e)
A(k) == \A i \in P("S", {}), j \in P("T", {1}) : PrintT(<<i, j>>)
B(k) == \E i \in P("S", {1, 2}), j \in P("T", {}) : PrintT(<<i, j>>)
C(k) == {i + j : i, j \in P("S", {})}
D(k) == \A i, j \in 1..(k - 1), l \in {1} : PrintT(<<i, j, l>>)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(x), B(x), C(x), D(x)>>
====
