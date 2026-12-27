---- MODULE StringNever ----
\* A string that TLC only makes in some states, and one that it never makes, because the condition in front of it does not hold. The code may ask for it, but has to go on.
EXTENDS Naturals, Sequences, TLC
VARIABLES x, w
Init == x = 0 /\ w = "p"
F(i) == IF i > 90 THEN "never" \o "made" ELSE IF i % 7 = 6 THEN "q" \o "r" ELSE "p"
Next == x' = (x + 1) % 60 /\ w' = F(x)
Inv == (w = "q" \o "r") => (x % 7 = 0)
P == [][w' # "zz" \o "y"]_<<x, w>>
====
