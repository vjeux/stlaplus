---- MODULE SequenceWithAReplacedConstant ----
\* <<K, 1>> where K is a constant with a value, and in an instance something else later: the first one must not stay for the second one.
EXTENDS Integers, Sequences, SequenceWithAReplacedConstanta
VARIABLES n, out
W == INSTANCE SequenceWithAReplacedConstanta WITH K <- n + 1
V(k) == INSTANCE SequenceWithAReplacedConstanta WITH K <- k * 2
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<Row(1), Row(n), W!Row(1), Row(n), V(n)!Row(1), V(5)!Deep(n), Deep(2), W!Deep(n)>>
====
