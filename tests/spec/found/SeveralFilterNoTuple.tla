---- MODULE SeveralFilterNoTuple ----
\* A filter over pairs whose set has numbers.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
P(n, e) == Print(<<n, e>>, e)
A(k) == {<<i, j>> \in {1, 2} : i < j}
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(x)>>
====
