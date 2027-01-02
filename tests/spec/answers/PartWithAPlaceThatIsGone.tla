---- MODULE PartWithAPlaceThatIsGone ----
\* The loop was asked for a list of 96 again and again, and its parts are there. Then the list gets shorter, and only the last places are missing, which had a 0: that is an error, at the first member that isn't there.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, s, out
Ask(q) == \E i \in 1..96 : q[i] = 7
Init == n = 0 /\ s = [i \in 1..96 |-> 0] /\ out = <<>>
Next == n < 30 /\ n' = n + 1 /\ s' = (IF n = 25 THEN SubSeq(s, 1, 90) ELSE [s EXCEPT ![n + 1] = 1]) /\ out' = Ask(s)
====
