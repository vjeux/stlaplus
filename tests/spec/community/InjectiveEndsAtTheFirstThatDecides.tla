---- MODULE InjectiveEndsAtTheFirstThatDecides ----
\* As BagEndsAtTheFirstThatDecides: IsInjective compares the values in the order in which the function was made, and ends at two equal ones. TLC fails at "a" before that.
EXTENDS Integers, TLC, Functions
VARIABLES n, b, x
Init == n = 0 /\ b = <<>> /\ x = TRUE
Next == n < 900 /\ n' = n + 1 /\ b' = (7 :> IF n > 800 THEN "a" ELSE 2) @@ (5 :> 1) @@ (6 :> 1) /\ x' = IsInjective(b')
====
