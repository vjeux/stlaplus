---- MODULE PrimeInEnabledTwice ----
\* The same with several values for x', of which TLC tries one after the other.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
Is(k) == IF k > 90 THEN FALSE ELSE x' = k
Eq(k) == IF k > 90 THEN 0 ELSE x' + k
Same(k) == IF k > 90 THEN FALSE ELSE UNCHANGED y
A(k) == ENABLED ((x' = 1 \/ x' = 2) /\ y' = 0 /\ out' = 0 /\ Eq(k) = 2 + k)
B(k) == ENABLED (x' \in 0..3 /\ y' = Eq(1) /\ out' = y' /\ y' = 4 /\ PrintT(<<"tried", x', Eq(k)>>))
C(k) == ENABLED (x' = 1 /\ y' \in {4, 5, 6} /\ out' = 0 /\ (Same(k) \/ Same(k)) /\ PrintT(<<"same", y'>>))
D(k) == ENABLED (Is(k) /\ y' = 1 /\ out' = 1 /\ Same(k))
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = <<A(x), B(x), C(x), D(x)>>
====
