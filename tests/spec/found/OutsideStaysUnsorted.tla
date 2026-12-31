---- MODULE OutsideStaysUnsorted ----
(* TLC works out the record once, before the search, and keeps it as it was written. It sorts a record for the fingerprint of a state, but it takes none of a state outside of the constraints, and here only such a state gets this one. So ToString shows it as it was written until the end.
   The search looks at such states, too, because their values may need a place in the rows. It may only do that with copies: else TLC's own record gets sorted, and the text is another one from then on. *)
EXTENDS Integers, Sequences, TLC
\* TLC sorts fields by where their names stand first in the text.
Order == [a |-> 0, b |-> 0]
VARIABLES n, q, x
Outside(r) == n < 40 /\ n' = n + 1 /\ q' = <<n>> /\ x' = r
Shows(r) == n < 40 /\ n % 5 = 4 /\ n' = n + 1 /\ q' = <<>> /\ x' = 0 /\ PrintT(<<n, ToString(r)>>)
On(r) == n < 40 /\ n' = n + 1 /\ q' = <<>> /\ x' = 0
Init == n = 0 /\ q = <<>> /\ x = 0
Next == \E r \in {[b |-> 1, a |-> 2]} : Outside(r) \/ Shows(r) \/ On(r)
Inside == Len(q) = 0
====
