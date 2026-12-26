---- MODULE BoundByTest ----
(* `k` is not larger than the sequence only where SubSeq has tested that. A name that is worked out there first, and whose value is known then, is used in the other case, too. *)
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, m, q, r
Init == n = 1 /\ m = 1 /\ q = <<>> /\ r = <<0, <<0>>>>
Next == \/ n' = (n % 20) + 1 /\ m' = (m % 7) + 1 /\ UNCHANGED <<q, r>>
        \/ n' = (n % 20) + 1 /\ q' = (IF Len(q) < 4 THEN Append(q, 1) ELSE <<>>) /\ UNCHANGED <<m, r>>
        \/ /\ UNCHANGED <<n, m, q>>
           /\ LET k == Cardinality(m..n)
                  e == IF \E i \in 1..k : i > 4 THEN <<1>> ELSE <<2>>
              IN r' = IF k > 0 /\ n <= Len(q) THEN <<Len(SubSeq(q, m, n)), e>> ELSE <<k, e>>
====
