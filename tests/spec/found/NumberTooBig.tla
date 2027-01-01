---- MODULE NumberTooBig ----
\* TLC has no value for a number above 2,147,483,647 and says so before it begins, also if nobody uses it, and names the first one that it comes to.
EXTENDS Naturals
VARIABLE x
Small == <<1, 2147483647>>
A(y) == IF y = 1 THEN 2147483649 ELSE 2147483650
B == 2147483648
Init == x = 0
Next == x < 3 /\ x' = x + 1
====
