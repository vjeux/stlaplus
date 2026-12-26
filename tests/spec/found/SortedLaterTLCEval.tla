---- MODULE SortedLaterTLCEval ----
(* TLC knows the field `a` first, so it writes [a |-> 1, b |-> 2] as soon as it has sorted this record. It keeps one object for a constant, and what stands in the domain of a function is only sorted when somebody compares it.
   The same with TLCEval of something constant, which TLC keeps, too. *)
EXTENDS Integers, Sequences, TLC
VARIABLES n, o
Order == [a |-> 0, b |-> 0]

Init == n = 0 /\ o = 0
Next == n < 40 /\ n' = n + 1 /\ o' = 0 /\ LET k == TLCEval([b |-> 2, a |-> 1] :> 7) IN (n = 5 => k = k) /\ (n > 30 => PrintT(<<n, ToString(k)>>))
====
