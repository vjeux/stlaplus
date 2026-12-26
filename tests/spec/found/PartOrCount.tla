---- MODULE PartOrCount ----
(* The number of members of an interval, and in one of two cases a part of a sequence with this length. Only there it is not larger than the sequence.
   The code took that for granted in the other case, too, and its interval was too short. *)
EXTENDS Integers, Sequences, FiniteSets
VARIABLES m, n, q, r
Init == m = 1 /\ n = 1 /\ q = <<>> /\ r = 0
Next == \/ /\ n' = (n % 9) + 1 /\ m' = (m % 4) + 1 /\ UNCHANGED <<q, r>>
        \/ /\ n' = (n % 9) + 1 /\ q' = (IF Len(q) < 3 THEN Append(q, 1) ELSE <<>>) /\ UNCHANGED <<m, r>>
        \/ /\ UNCHANGED <<m, n, q>>
           /\ LET k == Cardinality(m..n) IN r' = IF k > 0 /\ n <= Len(q) THEN Len(SubSeq(q, m, n)) ELSE Cardinality({i \in 1..k : i # 2})
====
