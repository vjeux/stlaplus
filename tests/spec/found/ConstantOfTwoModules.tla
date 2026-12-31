---- MODULE ConstantOfTwoModules ----
\* One definition of a module that the main module extends, and that an instance uses with something else in place of the constant: first the constant counts as known at each place, and as soon as a context has its name, everybody has to look at it once more.
EXTENDS Integers, Sequences, ConstantOfTwoModulesa
VARIABLES n, out
W == INSTANCE ConstantOfTwoModulesa WITH K <- n + 2
V(k) == INSTANCE ConstantOfTwoModulesa WITH K <- k
Q == <<11, 12, 13, 14, 15, 16>>
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<Row(1), Row(n), At(Q, 1), At(Q, n), W!Row(1), W!At(Q, n), Row(n), At(Q, n), V(4)!Row(n), V(1)!At(Q, 2), Row(5), At(Q, 3)>>
====
