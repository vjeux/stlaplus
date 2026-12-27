---- MODULE GroupKnown ----
\* In a group of actions something has to know which member it is: the module value as a function's argument, a string, a record, a set, a tuple. And a member for which TLC fails.
EXTENDS Naturals, TLC, FiniteSets
CONSTANTS a, b, c, d, e, f
P == {a, b, c, d, e, f}
R == [n : 1..6, t : {"x", "yy"}]
VARIABLES h, s, last
Init == h = [p \in P |-> 0] /\ s = {} /\ last = "none"
Step(p, r) == /\ h[p] < 2 /\ (r.t = "x" => p \in {a, b, c}) /\ h' = [h EXCEPT ![p] = @ + 1] /\ s' = (IF r.n > 4 THEN s \cup {<<r.n, r.t>>} ELSE s) /\ last' = r.t /\ Cardinality(s') < 4
Next == \E p \in P, r \in R : Step(p, r)
Inv == ~(h[a] = 2 /\ h[f] = 2 /\ last = "x" /\ s = {<<5, "yy">>, <<6, "x">>, <<6, "yy">>})
====
