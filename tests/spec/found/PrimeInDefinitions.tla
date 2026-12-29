---- MODULE PrimeInDefinitions ----
\* x' in definitions with arguments: beside x, in a LET, in a set, and as an argument.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
A(k) == k + x' * 10
B(k) == x' > x /\ (y' = y \/ P("y", y') > 0)
C(k) == LET z == P("z", x + k) IN <<z', x', z, z'>>
D(k) == {i \in 0..x' : i > k /\ i # y'}
E(k) == [x' EXCEPT !.a = k]
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = <<A(x), B(x), C(1), D(1)>>
====
