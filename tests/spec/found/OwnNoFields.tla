---- MODULE OwnNoFields ----
EXTENDS Integers, OwnBlank
\* java: OwnBlank
\* The same as `OwnNoSets` for records without fields: TLC never comes to an end with its one member. Before 1.47.0 the class was refused because of the word false in its constructor, and TLC did all of it.
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 60
Inv == n < 40 \/ \E r \in Blank(1) : r = r
====
