---- MODULE SeveralLength ----
\* A member of another length than the tuple of names. In a quantifier that is an error, and it comes when TLC gets to that member.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
P(n, e) == Print(<<n, e>>, e)
A(k) == \E <<i, j>> \in P("S", {<<1, 2>>, <<3>>}), l \in {1, 2} : PrintT(<<i, j, l>>) /\ FALSE
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(x)>>
====
