---- MODULE FairFieldsOfTwoKinds ----
\* The next-state relation asks whether one field of a record is a number, and only copies another one. A fair action asks both. The answer for the first field says nothing about the second one: that is a string in one state, TLC can't compare it with a number, and says so there, before it has made all states.
\* compiler: -Dstla.compile.infer=false -Dstla.compile.first=0
EXTENDS Integers
VARIABLES n, r, a, b
vars == <<n, r, a, b>>
Of(k, x, y) == CASE k % 3 = 0 -> [x |-> x, y |-> y] [] k % 3 = 1 -> [a |-> "u", x |-> x, y |-> y] [] OTHER -> [y |-> y, x |-> x, m |-> {x}]
Init == n = 0 /\ r = Of(0, 1, 2) /\ a = 0 /\ b = [z |-> 1]
One == r.x < 5 /\ b' = [z |-> r.y] /\ n < 15 /\ n' = n + 1 /\ r' = Of(n, n % 3, IF n = 12 THEN "s" ELSE (n * 2) % 5) /\ a' = r.x
Two == r.x < 5 /\ r.y < 1 /\ a' = 7
Spec == Init /\ [][One]_vars /\ WF_<<n, a>>(Two)
Live == <>(n > 5)
====
