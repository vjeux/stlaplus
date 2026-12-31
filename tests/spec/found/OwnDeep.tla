---- MODULE OwnDeep ----
EXTENDS Integers, Sequences, OwnDeeps
\* java: OwnDeeps
\* A value in a value, 150 and 250 times, made well. Each result of a user's operator is looked at with all its parts, but nobody goes deeper than 200: then TLC does everything. The answer has to be the same for both.
VARIABLES n, s
C == Deep(150, 7)
D == Deep(250, 7)
Init == n = 0 /\ s = <<0>>
Next == n' = (n + 1) % 60 /\ s' = IF n = 30 THEN Deep(250, n) ELSE IF n = 45 THEN Deep(150, n) ELSE s
Inv == n < 40 \/ (Len(C) = 1 /\ Len(D) = 1 /\ C = Deep(150, 7) /\ D = Deep(250, 7) /\ C # Deep(150, 8) /\ D # Deep(250, 8) /\ Len(s) = 1 /\ (n < 46 \/ s = Deep(150, 45)))
====
