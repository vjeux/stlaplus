---- MODULE GivenFoldThroughAnotherOne ----
\* As GivenFoldOfASortedBag. What the configuration gives for Second comes to First, for which it gives something, too, and another definition has sorted B before that.
EXTENDS Integers, TLC, Bags, BagsExt
B == SetToBag({5}) (+) SetToBag({3, 4})
E == B = B
Folded == FoldBag(LAMBDA x, y : <<x, y>>, <<>>, B)
CONSTANTS First, Second
Over == <<First, E>>
VARIABLES n, out
Init == n = 0 /\ out = Second
Next == n < 3 /\ n' = n + 1 /\ out' = <<First, n>>
Inv == n # 3
====
