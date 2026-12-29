---- MODULE SeveralNoTuple ----
\* The same for {e : ...}: another error.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
P(n, e) == Print(<<n, e>>, e)
A(k) == {<<i, j>> : <<i, j>> \in {1, 2}}
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(x)>>
====
