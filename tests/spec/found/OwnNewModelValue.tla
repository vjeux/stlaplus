---- MODULE OwnNewModelValue ----
EXTENDS Integers, OwnFresh
\* java: OwnFresh
\* compiler: -Dstla.compile.first=0
\* A model value that an operator makes, in the first state. TLC's list of all model values doesn't have it, and the compiled code has a number for each value in that list: it failed.
VARIABLES n, x
Init == n = 0 /\ x = Fresh(1)
Next == n' = (n + 1) % 60 /\ x' = x
Inv == n < 40 \/ {x} # {}
====
