---- MODULE NeverSortedWithSymmetry ----
(* TLC knows the field `a` first, so it writes [a |-> 1, b |-> 2] as soon as it has sorted this record. It keeps one object for a constant, and what stands in the domain of a function is only sorted when somebody compares it.
   With SYMMETRY, TLC takes the fingerprint of another state that is like this one, and the function in the state can stay as it was written. *)
EXTENDS Integers, Sequences, TLC
VARIABLES n, g, o
Order == [a |-> 0, b |-> 0]
CONSTANTS m1, m2
Sym == Permutations({m1, m2})
Init == n = 0 /\ g \in {m1, m2} /\ o = ([b |-> 2, a |-> 1] :> n)
Next == n < 40 /\ n' = n + 1 /\ g' \in {m1, m2} /\ o' = ([b |-> 2, a |-> 1] :> n) /\ (n > 30 => PrintT(<<n, ToString(o)>>))
====
