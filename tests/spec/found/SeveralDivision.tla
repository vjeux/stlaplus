---- MODULE SeveralDivision ----
\* A division by zero in the middle: what was printed before shows how far TLC got.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
P(n, e) == Print(<<n, e>>, e)
A(k) == \A i, j \in {1, 2} : i \div (j - 2) > 7 \/ PrintT(<<i, j>>)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(x)>>
====
