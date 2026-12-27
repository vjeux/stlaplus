---- MODULE SortedArgument ----
(* TLC works out the argument of an action once, before the search, and keeps the record as it was written until somebody compares it. The code has a sorted one of its own. If the code did the comparison in state 25, TLC's own record would never be sorted, and the texts after that would be other ones. *)
EXTENDS Integers, TLC
Order == [a |-> 0, b |-> 0]
VARIABLES n, p
Init == n = 0 /\ p = 0
Act(q) == n < 60 /\ n % 5 # 4 /\ n' = n + 1 /\ p' = 0 /\ (n = 25 => q = q)
Look(q) == n < 60 /\ n % 5 = 4 /\ n' = n + 1 /\ p' \in IF ToString(q) = "[a |-> 2, b |-> 1]" THEN {1} ELSE {1, 2}
Next == \E r \in {[b |-> 1, a |-> 2]} : Act(r) \/ Look(r)
====
