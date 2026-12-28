---- MODULE TwoWaysAfterAText ----
\* Whoever makes a text of a set sorts it. So the first constraint, which asks after that, finds only the function, which is not equal to it. In the last state there is no text before, and TLC fails.
EXTENDS Integers, TLC
CONSTANTS m1, m2
VARIABLES n, v
Init == n = 0 /\ v = {}
Next == n < 7 /\ n' = n + 1 /\ v' \in {{[z \in {1, 2} |-> 1], <<1, 1>>}}
Con == n > 0 => ((n = 7 \/ ToString(v) = "{<<1, 1>>}") /\ ([z \in {m1, m2} |-> 1] \in v \/ TRUE))
====
