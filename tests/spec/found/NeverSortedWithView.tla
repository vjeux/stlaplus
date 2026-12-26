---- MODULE NeverSortedWithView ----
(* TLC knows the field `a` first, so it writes [a |-> 1, b |-> 2] as soon as it has sorted this record. It keeps one object for a constant, and what stands in the domain of a function is only sorted when somebody compares it.
   With a VIEW, TLC takes the fingerprint of the view, and the function in the state stays as it was written. *)
EXTENDS Integers, Sequences, TLC
VARIABLES n, o
Order == [a |-> 0, b |-> 0]
View == n
Init == n = 0 /\ o = ([b |-> 2, a |-> 1] :> n)
Next == n < 40 /\ n' = n + 1 /\ o' = ([b |-> 2, a |-> 1] :> n) /\ (n > 30 => PrintT(<<n, ToString(o)>>))
====
