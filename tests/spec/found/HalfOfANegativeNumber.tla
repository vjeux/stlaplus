---- MODULE HalfOfANegativeNumber ----
\* TLC rounds in another way in Naturals than in Integers: -1 \div 2 is 0 here, and -1 there.
EXTENDS Naturals, TLC
VARIABLES n
H(x, k) == <<x \div k, x % k>>
G(k) == [i \in 0..6 |-> H(0 - i, k)]
Init == n = 1
Next == n < 4 /\ n' = n + 1
Seen == PrintT(G(n))
====
