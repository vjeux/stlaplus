---- MODULE SeveralFilterNoBoolean ----
\* The condition of a filter over pairs is no boolean for the second one.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
P(n, e) == Print(<<n, e>>, e)
A(k) == {<<i, j>> \in {<<1, 2>>, <<3, 4>>} : IF i = 3 THEN 7 ELSE TRUE}
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(x)>>
====
