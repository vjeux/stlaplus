---- MODULE TwoWaysLeftAsTheyAre ----
\* The other order: the tuple comes first and is equal to what is asked for, so TLC never gets to the function. An invariant sees the sorted set, which has only one of the two.
EXTENDS Integers
CONSTANTS m1, m2
VARIABLES n, v
Init == n = 0 /\ v = {<<1, 1>>, [z \in {1, 2} |-> 1]}
Next == n < 7 /\ n' = n + 1 /\ v' = {<<1, 1>>, [z \in {1, 2} |-> 1]}
Con == n % 2 = 1 => <<1, 1>> \in v
Inv == n % 2 = 1 => (v = {<<1, 1>>} /\ [z \in {1, 2} |-> 1] \in v)
====
