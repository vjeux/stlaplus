---- MODULE ConditionsOnParts ----
(* Three sequences, and each step replaces all of them by one of 64,000 functions, of which four conditions leave few. Each condition reads one part, so it's tested as soon as that part is known. The range is a set that TLC keeps as it was written, with the empty sequence in it. *)
EXTENDS Integers, Sequences
\* count: conditions on parts: 4 for 64000 members
VARIABLES log
Logs == UNION {[1..m -> 1..3] : m \in 0..3}
Prefix(s, t) == Len(s) <= Len(t) /\ SubSeq(t, 1, Len(s)) = s
Init == log = [i \in 1..3 |-> <<>>]
Extend(i) == /\ \A j \in 1..3 : Len(log[j]) <= Len(log[i])
             /\ log' \in [1..3 -> Logs]
             /\ Prefix(log[i], log'[i])
             /\ \A j \in 1..3 \ {i} : log'[j] = log[j]
Next == \E i \in 1..3 : Extend(i)
Inv == \E i \in 1..3 : \A j \in 1..3 : Prefix(log[j], log[i])
====
