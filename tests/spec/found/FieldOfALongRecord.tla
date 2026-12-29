---- MODULE FieldOfALongRecord ----
\* A record can have more or fewer fields in each state, and a name stands at another place then: the first one, the last one, one in the middle.
\* compiler: -Dstla.compile.infer=false -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, r, a, b, c
Long == [a |-> 1, b |-> 2, c |-> 3, d |-> 4, e |-> 5, f |-> 6, g |-> 7, h |-> 8, i |-> 9, j |-> FALSE]
Init == n = 0 /\ r = [b |-> 5] /\ a = 0 /\ b = 0 /\ c = 0
Next == n < 6 /\ n' = n + 1 /\ r' = (CASE n = 0 -> Long [] n = 1 -> [z |-> 1, b |-> 0] [] n = 2 -> [a |-> 3, b |-> {}] [] n = 3 -> [j |-> n, a |-> "x", b |-> Long] [] OTHER -> [Long EXCEPT !.b = n]) /\ a' = r.b /\ b' = (IF "j" \in DOMAIN r THEN r.j ELSE 0) /\ c' = (IF n > 0 THEN r'.b ELSE 9)
====
