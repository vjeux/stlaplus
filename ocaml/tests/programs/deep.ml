(* Recursion ten million levels deep, as OCaml allows it with its stack of 1 GiB. *)
let rec depth n = if n = 0 then 0 else 1 + depth (n - 1)
let rec build n = if n = 0 then [] else n :: build (n - 1)
let () = List.iter (fun n -> Printf.printf "%d %d %d\n%!" n (depth n) (List.length (build n))) [ 1000; 100000; 1000000; 10000000 ]
