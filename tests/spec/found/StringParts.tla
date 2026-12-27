---- MODULE StringParts ----
\* Parts of strings: SubSeq and Tail, also the empty string, and strings that only some states make. The set is printed in TLC's order.
EXTENDS Naturals, Sequences, TLC
VARIABLES n, s, t
W == "kdxbzqmaw"
Init == n = 0 /\ s = {} /\ t = W
Next == /\ n < 12 /\ n' = n + 1
        /\ \/ t' = (IF Len(t) > 1 THEN Tail(t) ELSE W) /\ s' = s \cup {t'}
           \/ n % 2 = 0 /\ t' = SubSeq(W, 1 + (n % 5), 3 + (n % 4)) /\ s' = {t'} \cup s
           \/ n % 3 = 0 /\ t' = SubSeq(t, 2, 1) \o "v" /\ s' = {x \o "v" : x \in {y \in s : Len(y) < 3}}
View == <<n, s, t>>
Say == (n = 12 /\ "v" \in s) => PrintT(s)
====
