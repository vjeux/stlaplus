---- MODULE SeveralNoBoolean ----
\* The body is no boolean for the last pair.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
P(n, e) == Print(<<n, e>>, e)
A(k) == \E i, j \in {1, 2} : PrintT(<<i, j>>) /\ (IF i + j = 4 THEN 5 ELSE FALSE)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(x)>>
====
