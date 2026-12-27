---- MODULE FormsOfScenes ----
\* form of a: 0..9
\* form of b: 0..9
\* form of c: 0..9
\* form of d: 0..9
\* form of e: 0..9
\* What is found with a name that a condition limits only holds as long as the condition does: also in a name that uses this one, in what an operator makes of it, in the next part of Next, and behind a disjunction whose second part is looked at last.
EXTENDS Integers
VARIABLES a, b, c, d, e
Init == a = 0 /\ b = 0 /\ c = 0 /\ d = 0 /\ e = 0
\* At most two of them are not 0, so there are few states.
Few == \A i, j, k \in 1..5 : i < j /\ j < k => <<a, b, c, d, e>>[i] = 0 \/ <<a, b, c, d, e>>[j] = 0 \/ <<a, b, c, d, e>>[k] = 0
Twice(p) == LET q == p + 0 IN IF q > 90 THEN 0 ELSE q
Wrap(p) == Twice(p) + 0
\* k uses m, and is looked at first where m is limited.
Uses == LET m == (a + 1) % 10 IN LET k == m + 0 IN a' = IF m < 3 /\ k < 90 THEN k ELSE k
\* The same through an operator.
Call == LET m == (b + 1) % 10 IN LET k == Wrap(m) IN b' = IF m < 3 /\ k < 90 THEN k ELSE k
\* The second part of the disjunction limits m last.
Last == LET m == (c + 1) % 10 IN (d' = d \/ (m < 3 /\ d' = d)) /\ c' = m
\* An operator that sees m from around it.
Sees == LET m == (e + 1) % 10 IN LET W(p) == p + m IN LET k == W(0) IN e' = IF m < 3 /\ k < 90 THEN k ELSE k
Next == \/ Sees /\ UNCHANGED <<a, b, c, d>>
        \/ Uses /\ UNCHANGED <<b, c, d, e>>
        \/ Call /\ UNCHANGED <<a, c, d, e>>
        \/ Last /\ UNCHANGED <<a, b, e>>
        \/ LET n == (d + 1) % 10 IN \/ (n < 3 /\ d' = n /\ UNCHANGED <<a, b, c, e>>)
                                    \/ (n >= 3 /\ d' = n /\ UNCHANGED <<a, b, c, e>>)
====
