(* Signals in a program whose fibers are threads in the port: handlers run whoever computes, whoever waits, and children are
   noticed. The calls of [Unix] are the ones that the package eio uses. *)

open Effect
open Effect.Deep

type _ Effect.t += Yield : unit Effect.t | Wait_child : unit Effect.t

let queue : (unit -> unit) Queue.t = Queue.create ()
let children : (unit, unit) continuation list ref = ref []
let ended = ref 0
let say fmt = Printf.printf (fmt ^^ "\n%!")

let rec schedule () = match Queue.take_opt queue with Some f -> f () | None -> ()

let fiber f =
  match_with f ()
    { retc = (fun () -> incr ended; schedule ());
      exnc = (fun e -> say "exception %s" (Printexc.to_string e); schedule ());
      effc =
        (fun (type a) (e : a Effect.t) ->
          match e with
          | Yield -> Some (fun (k : (a, unit) continuation) -> Queue.add (fun () -> continue k ()) queue; schedule ())
          | Wait_child -> Some (fun (k : (a, unit) continuation) -> children := k :: !children; schedule ())
          | _ -> None) }

let results = ref []

let child n =
  let pid = Unix.create_process "/bin/sh" [| "sh"; "-c"; Printf.sprintf "exit %d" n |] Unix.stdin Unix.stdout Unix.stderr in
  let rec reap () =
    match Unix.waitpid [ Unix.WNOHANG ] pid with
    | 0, _ -> perform Wait_child; reap ()
    | _, Unix.WEXITED k -> results := Printf.sprintf "child %d ended with %d" n k :: !results
    | _ -> results := Printf.sprintf "child %d ended in another way" n :: !results
  in
  reap ()

let () =
  let usr = ref 0 in
  Sys.set_signal Sys.sigusr1 (Sys.Signal_handle (fun _ -> incr usr));
  (* A fiber that exists before the handler for children does. *)
  Queue.add (fun () -> fiber (fun () -> perform Yield; say "early fiber")) queue;
  schedule ();
  Sys.set_signal Sys.sigchld (Sys.Signal_handle (fun _ -> List.iter (fun k -> Queue.add (fun () -> continue k ()) queue) !children; children := []));
  for n = 1 to 5 do Queue.add (fun () -> fiber (fun () -> child n)) queue; schedule () done;
  let rec wait () =
    if !children <> [] || not (Queue.is_empty queue) then begin
      (try ignore (Unix.select [] [] [] 5.) with Unix.Unix_error (Unix.EINTR, _, _) -> ());
      schedule ();
      wait ()
    end
  in
  wait ();
  List.iter (say "%s") (List.sort compare !results);
  say "%d fibers ended" !ended;
  (* A handler runs in a fiber that computes. *)
  fiber (fun () ->
      Unix.kill (Unix.getpid ()) Sys.sigusr1;
      let l = ref [] in
      while !usr = 0 do l := List.init 1000 Fun.id; ignore (List.map succ !l) done;
      say "signal while a fiber computes");
  (* Without a handler the signal ends the program, whatever fiber runs. *)
  let pid = Unix.create_process "/bin/sh" [| "sh"; "-c"; Printf.sprintf "kill -TERM %d" (Unix.getpid ()) |] Unix.stdin Unix.stdout Unix.stderr in
  ignore (pid : int);
  fiber (fun () -> while true do (try ignore (Unix.select [] [] [] 10.) with Unix.Unix_error (Unix.EINTR, _, _) -> ()) done);
  say "not reached"
