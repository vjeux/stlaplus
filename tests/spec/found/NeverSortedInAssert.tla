---- MODULE NeverSortedInAssert ----
(* TLC knows the field `a` first, so it writes [a |-> 1, b |-> 2] as soon as it has sorted this record. It keeps one object for a constant, and what stands in the domain of a function is only sorted when somebody compares it.
   The same with the text of Assert. *)
EXTENDS Integers, Sequences, TLC
VARIABLES n, o
Order == [a |-> 0, b |-> 0]
View == n
Init == n = 0 /\ o = ([b |-> 2, a |-> 1] :> n)
Next == n < 40 /\ n' = n + 1 /\ o' = ([b |-> 2, a |-> 1] :> n) /\ (n = 35 => Assert(FALSE, o))
====
