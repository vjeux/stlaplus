---- MODULE GivenFoldOfASortedBag ----
\* B is written out of order. TLC works Folded out each time that First is used, and by then B has its value, which is sorted: the fold ends with 3. The value from before all definitions had one was kept, and that was 5.
EXTENDS Integers, TLC, BagsExt
B == (5 :> 1) @@ (3 :> 1)
Folded == FoldBag(LAMBDA x, y : IF y = 0 THEN x ELSE y, 0, B)
CONSTANT First
VARIABLE n
Init == n = First
Next == n < 9 /\ n' = n + 1
Inv == n # 3
====
