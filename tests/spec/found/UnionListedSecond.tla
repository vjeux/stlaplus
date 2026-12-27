---- MODULE UnionListedSecond ----
\* For A \cup B where only B is listed, TLC looks into B first, and there a value of another kind is an error. So to look for a number in Nat \cup {"none"} fails, and with {"none"} \cup Nat it is the same.
EXTENDS Integers
VARIABLES x, n
Init == x = 0 /\ n = 0
Next == n < 20 /\ n' = n + 1 /\ x' = IF n % 7 = 6 THEN "none" ELSE n % 5
Right == n < 9 \/ (x \in Nat \cup {-1, 7}) \/ x = "none" \/ TRUE
Wrong == n < 9 \/ (x \in Nat \cup {"none"}) \/ TRUE
====
