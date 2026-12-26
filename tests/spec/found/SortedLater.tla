---- MODULE SortedLater ----
(* TLC knows the field `a` first, so it writes [a |-> 1, b |-> 2] as soon as it has sorted this record. It keeps one object for a constant, and what stands in the domain of a function is only sorted when somebody compares it.
   Here that is in state 5, in another action than the one that looks at the text. *)
EXTENDS Integers, Sequences, TLC
VARIABLES n, o
Order == [a |-> 0, b |-> 0]
K == ([b |-> 2, a |-> 1] :> 7)
Init == n = 0 /\ o = 0
A == n < 40 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = o /\ (n = 5 => K = K)
B == n < 40 /\ n % 10 = 9 /\ n' = n + 1 /\ o' = o /\ ToString(K) = "([a |-> 1, b |-> 2] :> 7)"
Next == A \/ B
====
