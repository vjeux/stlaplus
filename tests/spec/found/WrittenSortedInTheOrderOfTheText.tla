---- MODULE WrittenSortedInTheOrderOfTheText ----
\* With a VIEW, TLC sorts all parts of a state before it asks for the view, in the order in which it has them, and the first one that can't be sorted is in the error: here bb, because it stands in front of aa in the text.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
R(i) == [cc |-> i, bb |-> {i, "b"}, aa |-> {<<i>>, 7}]
Init == First.aa = 0 /\ n = 0 /\ out = [cc |-> 0, bb |-> {}, aa |-> {}]
Next == n < 3 /\ n' = n + 1 /\ out' = IF n = 2 THEN R(n) ELSE [cc |-> n, bb |-> {n, 1}, aa |-> {2}]
Seen == <<n, out.cc>>
====
