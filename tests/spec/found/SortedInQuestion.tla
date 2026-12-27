---- MODULE SortedInQuestion ----
(* The same, but it is a question to the evaluator that compares the argument, and that has a copy, too. *)
EXTENDS Integers, TLC
Order == [a |-> 0, b |-> 0]
VARIABLES n, p
Init == n = 0 /\ p = 0
Act(q) == n < 60 /\ n % 5 # 4 /\ n' = n + 1 /\ p' = 0 /\ (n = 25 => (LET f[i \in 0..60] == IF i = 0 THEN q = q ELSE f[i - 1] IN f[n]))
Look(q) == n < 60 /\ n % 5 = 4 /\ n' = n + 1 /\ PrintT(ToString(q)) /\ p' = 1
Next == \E r \in {[b |-> 1, a |-> 2]} : Act(r) \/ Look(r)
====
