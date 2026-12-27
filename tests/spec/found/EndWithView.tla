---- MODULE EndWithView ----
\* With a view, the state in the trace can be another one than the one that the search has found: TLC makes it again from its fingerprint.
EXTENDS Naturals
VARIABLES x, y, last
Init == x = 0 /\ y = 0 /\ last = "none"
Next == \/ x < 30 /\ x' = x + 1 /\ y' = y /\ last' = "x"
        \/ y < 30 /\ y' = y + 1 /\ x' = x /\ last' = "y"
Inv == x + 2 * y # 41
Look == <<x, y>>
====
