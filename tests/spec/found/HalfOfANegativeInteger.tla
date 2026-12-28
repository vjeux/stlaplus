---- MODULE HalfOfANegativeInteger ----
\* The same with Integers, where -1 \div 2 is -1.
EXTENDS Integers, TLC
VARIABLES n
H(x, k) == <<x \div k, x % k>>
G(k) == [i \in 0..6 |-> H(0 - i, k)]
Init == n = 1
Next == n < 4 /\ n' = n + 1
Seen == PrintT(G(n))
====
