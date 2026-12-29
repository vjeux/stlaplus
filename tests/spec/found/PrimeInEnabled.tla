---- MODULE PrimeInEnabled ----
\* Definitions with x' and UNCHANGED inside of ENABLED, where the next state is one that TLC looks for.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
A(k) == ENABLED (x' = k /\ y' = x' + 1 /\ out' = 0 /\ UNCHANGED out)
B(k) == k >= 0 /\ x' = k /\ UNCHANGED y
C(k) == ENABLED (B(k) /\ out' = <<>>)
E(k) == k > 1 /\ x' = 2
D(k) == ENABLED (x' \in {1, 2} /\ y' = 1 /\ out' = 1 /\ E(x'))
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = <<A(x), C(x), D(x), ENABLED (B(x) /\ out' = out)>>
====
