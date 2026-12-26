---- MODULE MovedToFirst ----
\* Each set of a set gets one more member, and several of them become the first one of the new set. Their bits were taken for the bit of that one, so there were sets that nothing had made.
EXTENDS Integers, FiniteSets, TLC
CONSTANTS P, p1, p2
VARIABLES n, fam, all
Init == n = 0 /\ fam \in {{{p1}}, {{p2}}, {{}}, {{}, {p1}}} /\ all = UNION fam
Add(r) == n < 9 /\ n' = n + 1 /\ fam' = {z \cup {r} : z \in fam} /\ all' = all \cup {r}
None == n < 9 /\ n' = n + 1 /\ fam' = fam \cup {{}} /\ UNCHANGED all
Back(r) == n < 9 /\ n' = n + 1 /\ fam' = {{r}} /\ all' = {r}
Next == (\E r \in P : Add(r)) \/ None \/ (\E r \in P : Back(r))
Spec == Init /\ [][Next]_<<n, fam, all>>
Same == all = UNION fam
====
