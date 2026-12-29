---- MODULE FilterWithAKnownValue ----
\* compiler: -Dstla.compile.after=3 -Dstla.compile.machine=2
\* One filter, at one place in the text, that looks at the next value of s: an interval from k on, and k is another known number on each way to it. The code that is made for one way has that number in it, so it must not answer for the others.
EXTENDS Integers
VARIABLES i, s, b
Pairs == (0..15) \X (0..15)
To(k) == s' = k..(i % 13) /\ b' = {p \in Pairs : p[1] \in s' /\ p[2] = 3}
Init == i = 0 /\ s = 1..1 /\ b = {}
Next == i < 60 /\ i' = i + 1 /\ (To(1) \/ To(3) \/ To(6))
====
