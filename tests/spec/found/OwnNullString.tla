---- MODULE OwnNullString ----
EXTENDS Integers, Sequences, OwnNulls
\* java: OwnNulls
\* A string without a text in a state. TLC fails, and the text of that error is Java's: it names the method that TLC calls first.
VARIABLES n, s
Init == n = 0 /\ s = "a"
Next == n' = (n + 1) % 60 /\ s' = IF n = 30 THEN Nothing(5) ELSE s
Inv == n < 60
====
