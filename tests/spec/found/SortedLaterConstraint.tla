---- MODULE SortedLaterConstraint ----
(* TLC knows the field `a` first, so it writes [a |-> 1, b |-> 2] as soon as it has sorted this record. It keeps one object for a constant, and what stands in the domain of a function is only sorted when somebody compares it.
   The constraint holds. *)
EXTENDS Integers, Sequences, TLC
VARIABLES n, o
Order == [a |-> 0, b |-> 0]
K == ([b |-> 2, a |-> 1] :> 7)
Init == n = 0 /\ o = 0
A == n < 40 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = o /\ (n = 5 => K = K)
B == n < 40 /\ n % 10 = 9 /\ n' = n + 1 /\ o' = o
Next == A \/ B
Con == n < 9 \/ ToString(K) = "([a |-> 1, b |-> 2] :> 7)"
====
