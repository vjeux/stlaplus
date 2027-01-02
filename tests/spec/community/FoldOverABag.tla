---- MODULE FoldOverABag ----
\* FoldBag goes through the arguments of a function in the order in which it was made, until TLC sorts it. The number of the function says nothing about that, so TLC does it (QuietTool.AS_MADE).
EXTENDS Integers, TLC, Bags, BagsExt
VARIABLES n, b
Init == n = 0 /\ b = <<>>
Next == n < 300 /\ \E r \in 1..2 : n' = n + 1 /\ b' = IF n % 5 = 4 THEN <<>> ELSE b (+) SetToBag({7 - (n % 5), r})
Con == FoldBag(LAMBDA a, x : (3 * a + x) % 101, 1, b) % 3 = 1 \/ n % 3 = 0
====
