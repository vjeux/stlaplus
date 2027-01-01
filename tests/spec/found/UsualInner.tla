---- MODULE UsualInner ----
EXTENDS Integers
Says(k) == k + 1
---- MODULE Deep ----
LOCAL INSTANCE TLC
Loud(k) == IF k > 0 /\ k < 9 /\ PrintT(<<"deep", k>>) THEN k + 1 ELSE 0
====
D == INSTANCE Deep
Uses(k) == IF k > 0 /\ k < 9 THEN D!Loud(k) + 0 * k ELSE 0
====
