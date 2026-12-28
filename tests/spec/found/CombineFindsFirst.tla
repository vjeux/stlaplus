---- MODULE CombineFindsFirst ----
\* The same arguments as in CombineComparesAll, but the equal one stands first: TLC finds it before it comes to the one that can't be compared, and goes on.
EXTENDS Integers, TLC
CONSTANTS m1, m2
VARIABLES n, v
Init == n = 0 /\ v = 0
Next == n < 7 /\ n' = n + 1 /\ v' = ([z \in {1, 2} |-> 1] :> 1 @@ <<1, 1>> :> 2 @@ <<1>> :> n)
====
