---- MODULE ChooseFromNumbers ----
\* CHOOSE from an interval, up to its last number.
EXTENDS Integers, TLC
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == n < 6 /\ n' = n + 1 /\ out' = <<CHOOSE i \in n..(n + 3) : i >= n + 3, CHOOSE i \in 0..n : i = n, CHOOSE i \in n..n : TRUE, CHOOSE i \in (0 - n)..n : i * i = n * n>>
====
