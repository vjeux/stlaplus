---- MODULE FilterSortsWhatItShows ----
\* TLC keeps K as it was written and goes through it again each time. The condition makes a text of D and sorts D behind it, so from the second time on no member is left. Here the members of the first time were kept. TLC can't make the trace for it, because its own answer changes.
EXTENDS Integers, TLC, FiniteSets
Names == [a |-> 0, b |-> 0]
D == ([b |-> 2, a |-> 1] :> 7)
K == {x \in SUBSET {1, 2, 3} : ToString(D) = "([b |-> 2, a |-> 1] :> 7)" /\ D = D}
VARIABLES n, out
Init == n = 0 /\ out = 0
Next == n < 6 /\ n' = n + 1 /\ out' = {Cardinality(x) : x \in K}
====
