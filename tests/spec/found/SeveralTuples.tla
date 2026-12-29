---- MODULE SeveralTuples ----
\* Tuples of names, alone and beside others. A filter leaves members of another length out.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
P(n, e) == Print(<<n, e>>, e)
A(k) == \A <<i, j>> \in P("S", {<<2, 1>>, <<1, k>>}), l \in {k, 5} : PrintT(<<i, j, l>>)
B(k) == \E <<i, j>> \in P("S", (1..2) \X {k}) : PrintT(<<i, j>>) /\ i = 2
C(k) == {<<j, i>> : <<i, j>> \in {<<1, 2>>, <<3, k>>}}
D(k) == {<<i, j>> \in P("S", {<<1, 2>>, <<k, 1>>, <<3, 3>>}) : PrintT(i) /\ i < j}
E(k) == {<<i, j>> \in {<<1, 2>>, <<1>>, <<k, 1, 3>>, <<2, 9>>} : i < j}
F(k) == \A <<i, j>> \in {<<1, 2>>}, <<l, m, n>> \in {<<3, 4, k>>, <<5, 6, 7>>} : PrintT(<<i, j, l, m, n>>)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(x), B(x), C(x), D(x), E(x), F(x)>>
====
