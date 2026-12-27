---- MODULE SortedInFunction ----
(* Go uses itself, so the code makes a function for it, and q is one of its arguments. The function for Act(K) also does for Act(r), because both values are equal. But TLC has only sorted K. Here Go(4) sorts the record of the other action in state 25. *)
EXTENDS Integers, TLC
Order == [a |-> 0, b |-> 0]
K == [b |-> 1, a |-> 2]
VARIABLES n, p
Init == n = 0 /\ p = 0
Act(q) == n < 60 /\ n % 5 # 4 /\ n' = n + 1 /\ p' = 0 /\ (n = 25 => LET RECURSIVE Go(_)
                                                                    Go(i) == IF i = 0 THEN q = q ELSE Go(i - 1)
                                                                IN Go(n % 7))
Look(q) == n < 60 /\ n % 5 = 4 /\ n' = n + 1 /\ p' \in IF ToString(q) = "[a |-> 2, b |-> 1]" THEN {1} ELSE {1, 2}
Next == Act(K) \/ \E r \in {[b |-> 1, a |-> 2]} : Act(r) \/ Look(r)
====
