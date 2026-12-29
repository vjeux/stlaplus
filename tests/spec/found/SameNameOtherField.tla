---- MODULE SameNameOtherField ----
\* Two fields of the same record, in two conditions one behind the other, and one field of two records: whoever takes one for the other gives another value. The records have other fields in each state, so their form is not known.
\* compiler: -Dstla.compile.infer=false -Dstla.compile.first=0
EXTENDS Integers
VARIABLES n, r, s, a, b, c
Of(k, x, y) == CASE k % 4 = 0 -> [x |-> x, y |-> y] [] k % 4 = 1 -> [a |-> "u", x |-> x, y |-> y] [] k % 4 = 2 -> [y |-> y, x |-> x, m |-> {x}] [] OTHER -> [b |-> <<x>>, y |-> y, x |-> x, z |-> FALSE]
Init == n = 0 /\ r = Of(0, 1, 2) /\ s = Of(1, 3, 1) /\ a = 0 /\ b = 0 /\ c = 0
One == n < 12 /\ n' = n + 1 /\ r' = Of(n, n % 3, n % 4) /\ s' = (IF n % 2 = 0 THEN r ELSE Of(n + 2, 2, n % 5)) /\ a' = (IF r.x = 1 THEN (IF r.y = 1 THEN 1 ELSE 2) ELSE 3) /\ b' = (IF r.y = s.y THEN r.x ELSE s.x) /\ c' = (c + r.x * 3 + r.y * 5 + s.x * 7 + s.y * 11) % 4
Two == n > 3 /\ r.x > s.x /\ r.y < s.y + 2 /\ c < 3 /\ c' = c + 1 /\ a' = r.x - s.y /\ b' = s.x + r.y /\ UNCHANGED <<n, r, s>>
Three == n > 3 /\ r.y > s.x /\ r.x < s.y + 2 /\ c < 3 /\ c' = c + 1 /\ a' = r.y - s.x /\ b' = s.y /\ UNCHANGED <<n, r, s>>
Next == One \/ Two \/ Three
Inv == (r.x + s.y < 9) /\ (r.y + s.x < 9)
====
