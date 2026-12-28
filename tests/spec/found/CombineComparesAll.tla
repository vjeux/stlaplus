---- MODULE CombineComparesAll ----
\* f @@ g: TLC compares an argument of g with those of f until it finds an equal one. A function over {m1, m2} can't be compared with one over {1, 2}, and it stands in front of the equal one, which is written in another way (<<1, 1>>). So this ends with an error.
EXTENDS Integers, TLC
CONSTANTS m1, m2
VARIABLES n, v
Init == n = 0 /\ v = 0
Next == n < 7 /\ n' = n + 1 /\ v' = ([z \in {m1, m2} |-> 1] :> 2 @@ [z \in {1, 2} |-> 1] :> 1 @@ <<1, 1>> :> 2)
====
