---- MODULE KeptWithout ----
\* Both sets are in the state, and TLC keeps their union without a list: x' \in f \cup g goes through f, and then through g. So <<9, 9>> comes before <<1, 1>>. If the code had a list for that union, they would come in order.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, f, g, x
Init == n = 0 /\ f = {5, 9} \X {9} /\ g = {1, 2} \X {1} /\ x = <<0, 0>>
Next == n < 6 /\ n' = n + 1 /\ x' \in (f \cup g) /\ UNCHANGED <<f, g>>
Say == PrintT(<<n, x>>)
====
