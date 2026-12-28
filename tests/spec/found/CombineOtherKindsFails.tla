---- MODULE CombineOtherKindsFails ----
\* @@ with arguments of one function that TLC can't compare with those of the other one, or only with some of them: it fails, but only where it comes to compare the two.
EXTENDS Naturals, TLC
CONSTANTS m1, m2, Last
VARIABLES f, n
Init == f = (2 :> 0) @@ (3 :> 1) /\ n = 0
With(k) == CASE k = 0 -> (1 :> 5) @@ (3 :> 6) [] k = 1 -> (m1 :> 1) @@ (4 :> 2) [] k = 2 -> (m2 :> 1) [] k = 3 -> (<<1, 2>> :> 1) [] OTHER -> ("a" :> 1)
Next == n < Last /\ n' = n + 1 /\ f' = (IF n % 2 = 0 THEN f @@ With(n) ELSE With(n) @@ f)
Inv == n < 9
====
