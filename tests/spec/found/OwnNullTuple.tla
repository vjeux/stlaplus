---- MODULE OwnNullTuple ----
EXTENDS Integers, Sequences, OwnNulls
\* java: OwnNulls
\* A sequence whose only value is a null. For TLC there is nothing at that place, so EXCEPT says so and changes nothing.
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 60
Inv == n < 40 \/ ([Nothing(4) EXCEPT ![1] = 5] # <<5>>)
====
