---- MODULE PossibleForgetsAReplacedNumber ----
\* For _POSSIBLE, TLC goes through all definitions once more and gives each number its value. What the configuration puts in place of Before is kept with the number that stands there, and so it is lost. That of Sum stays.
EXTENDS Naturals, PossibleForgetsAReplacedNumbera
VARIABLES n, out
After == n
Init == n = 0 /\ out = <<>>
Next == n < 9 /\ n' = n + 1 /\ out' = <<Asks, Text, Sum>>
Reached == n = 5
Inv == n < 7
====
