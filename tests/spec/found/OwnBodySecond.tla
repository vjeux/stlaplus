---- MODULE OwnBodySecond ----
EXTENDS Integers, OwnBodies
\* java: OwnBodies
\* As OwnBodyFirst, with the other method, evalBody(Context, int), which the first one calls.
VARIABLES n, f
Init == n = 0 /\ f = [x \in {{}} |-> 10]
Next == n < 20 /\ n' = n + 1 /\ f' = Second([x \in SUBSET {0, n % 3} |-> n + 1])
Inv == \A x \in DOMAIN f : f[x] = n + 10
====
