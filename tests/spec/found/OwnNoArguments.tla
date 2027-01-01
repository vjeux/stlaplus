---- MODULE OwnNoArguments ----
EXTENDS Integers, Sequences, OwnNulls
\* java: OwnNulls
\* A function with a value and without a list of arguments. TLC only fails where somebody looks for an argument. Here it had failed in the operator already that makes it.
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 60
Inv == n < 40 \/ (LET f == Nothing(11) IN n < 50 \/ f[1] = 1)
====
