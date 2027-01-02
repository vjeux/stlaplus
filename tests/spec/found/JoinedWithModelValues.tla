---- MODULE JoinedWithModelValues ----
EXTENDS Integers
\* Where x = 2, <<2, <<1, 1>>>> is equal to a member of v. But TLC comes to <<2, [z \in {m1, m2} |-> 1]>> first when it looks for its place, and can't compare the two. Whoever looks for a shorter way finds the equal one at once (Terms.join).
CONSTANTS m1, m2
VARIABLES n, x, v
Init == n = 0 /\ x \in 1..2 /\ v = IF x = 1 THEN {1, 2} \X [{1, 2} -> {1}] ELSE {1, 2} \X ([{m1, m2} -> {1}] \cup [{1, 2} -> {1}])
Next == n < 900 /\ n' = n + 1 /\ x' = x /\ v' = IF n = 850 THEN v \cup ({1, 2} \X {<<1, 1>>}) ELSE v
====
