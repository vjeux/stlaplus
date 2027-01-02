---- MODULE PartWithPlacesThatComeLater ----
\* The loop reads places behind the end of a short list, and only asks for them when `m` says that the list is long enough. Its text doesn't ask for the length, so the list counts by its places alone: if one of them isn't there, there is no question. At the end, a loop asks for such a place without looking, and that is an error, although the long list with a 0 there was all right just before.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, s, out
Ask(q, m) == {i \in 1..96 : i <= m /\ q[i] = 0}
Same(q) == \E i \in 1..96 : q[i] = 7
Init == n = 0 /\ s = [i \in 1..96 |-> 0] /\ out = <<>>
Next == n < 40 /\ n' = n + 1 /\ s' = [s EXCEPT ![n + 1] = 1] /\ out' = <<Ask(s, 96), Ask(SubSeq(s, 1, 70), 70), Ask(SubSeq(s, 1, 90 + (n % 5)), 90 + (n % 5)), Ask(SubSeq(s, 1, 90), 89), IF n = 35 THEN Same(SubSeq(s, 1, 90)) ELSE Same(s)>>
====
