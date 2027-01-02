---- MODULE OwnBodyFirst ----
EXTENDS Integers, OwnBodies
\* java: OwnBodies
\* For a list of all values of a function, TLC calls its method evalBody(Context), once for each. A class of the user's that extends FcnLambdaValue can have its own, which adds 10 here. Nobody asked it any more (FcnLambdaValue.toFcnRcd).
VARIABLES n, f
Init == n = 0 /\ f = [x \in {{}} |-> 10]
Next == n < 20 /\ n' = n + 1 /\ f' = First([x \in SUBSET {0, n % 3} |-> n + 1])
Inv == \A x \in DOMAIN f : f[x] = n + 10
====
