(* Gives tlapm and its port answers of SANY that are damaged, and compares what they say about them.

     sany_answers [-j JOBS] [-s SEED] [-n COUNT] [-w DIR] REFERENCE PORT JAVA OPTIONS... -- FILES...

   With --parser sany the proof manager runs `java`, and SANY prints the module as XML. JAVA is asked once for each of FILES. Then
   COUNT answers are made from these: something was taken away, doubled, exchanged, renamed or replaced by something else of the same
   answer. Both programs get each of them from a `java` that only prints it: this program, when its name is `java`. OPTIONS are those
   of tlapm. Most of these answers are refused, with a message that shows a part of them. The port has no backtraces, so these are
   taken out of the messages. *)

let read f = In_channel.with_open_bin f In_channel.input_all
let write f s = Out_channel.with_open_bin f (fun oc -> output_string oc s)
let rnd = Random.State.int
let concat a = String.concat "" (Array.to_list a)

(* ---------------------------------------------------------------- damages *)

(** Tags, and what stands between them. *)
let pieces s =
  let n = String.length s in
  let find t i = let k = String.length t in let rec go i = if i + k > n then n else if String.sub s i k = t then i else go (i + 1) in go i in
  let rec go i acc =
    if i >= n then List.rev acc
    else
      let z =
        if s.[i] <> '<' then find "<" i
        else if i + 9 <= n && String.sub s i 9 = "<![CDATA[" then min n (find "]]>" i + 3)
        else min n (find ">" i + 1)
      in
      go z (String.sub s i (z - i) :: acc)
  in
  Array.of_list (go 0 [])

let opens t = String.length t > 2 && t.[0] = '<' && t.[1] <> '/' && t.[1] <> '!' && t.[1] <> '?' && t.[String.length t - 2] <> '/'
let closes t = String.length t > 2 && t.[0] = '<' && t.[1] = '/'
let is_text t = t <> "" && t.[0] <> '<'
let name t = if closes t then String.sub t 2 (String.length t - 3) else String.sub t 1 (String.length t - 2)

(** Where the element ends that begins at [i]. *)
let until l i =
  let rec go k depth = if k >= Array.length l then k - 1 else
    let depth = if opens l.(k) then depth + 1 else if closes l.(k) then depth - 1 else depth in
    if depth <= 0 then k else go (k + 1) depth in
  go i 0

let damage st s =
  let l = pieces s in
  let n = Array.length l in
  let any p = let rec go k = let i = rnd st n in if k = 0 || p l.(i) then i else go (k - 1) in go 1000 in
  let element () = let a = any opens in a, until l a in
  (* Small ones are more interesting: a large one hits something at the outside. *)
  let small () = let rec go k = let a, z = element () in if k = 0 || z - a < 40 then a, z else go (k - 1) in go 20 in
  let part a z = concat (Array.sub l a (max 0 (z - a))) in
  let with_ a z t = part 0 a ^ t ^ part (z + 1) n in
  match rnd st 16 with
  | 0 | 1 -> let a, z = small () in with_ a z ""
  | 2 -> let a, z = small () in with_ a z (part a (z + 1) ^ part a (z + 1))
  | 3 | 4 -> let a, z = small () and b, y = small () in with_ a z (part b (y + 1))
  | 5 -> let a, z = small () in with_ a z (l.(a) ^ l.(z))
  | 6 | 7 ->
      let a, z = small () in
      let t = match rnd st 4 with 0 -> "Strange" | _ -> name l.(any opens) in
      l.(a) <- "<" ^ t ^ ">";
      l.(z) <- "</" ^ t ^ ">";
      concat l
  | 8 | 9 -> l.(any is_text) <- l.(any is_text); concat l
  | 10 -> l.(any is_text) <- (match rnd st 6 with 0 -> "0" | 1 -> "-1" | 2 -> "99999999999999999999" | 3 -> "" | 4 -> " x&amp;\"y\\ " | _ -> string_of_int (rnd st 1000)); concat l
  | 11 -> let a, z = small () in with_ a z (l.(any is_text))
  | 12 -> let a, z = small () in with_ a z ("<" ^ name l.(any opens) ^ ">" ^ part a (z + 1) ^ "</Other>")
  | 13 -> String.sub s 0 (rnd st (String.length s))
  | 14 -> l.(rnd st n) <- ""; concat l
  | _ -> let i = rnd st (String.length s) in String.sub s 0 i ^ String.make 1 (Char.chr (if rnd st 3 = 0 then rnd st 256 else 33 + rnd st 94)) ^ String.sub s (i + 1) (String.length s - i - 1)

(* ---------------------------------------------------------------- runs *)

(** Without the lines of a backtrace, which stand in the text of an exception here, and without the times. *)
let trace = Str.regexp "\\\\n\\(Raised at\\|Re-raised at\\|Called from\\|Raised by primitive operation at\\) \\([^\\\\]\\|\\\\\"\\)*"
let lines = Str.regexp "^ *\\(Raised at\\|Re-raised at\\|Called from\\|Raised by primitive operation at\\) .*\n"
let clean s = s |> Str.global_replace trace "" |> Str.global_replace lines ""

(** In a directory of its own, since the proof manager leaves files behind that the next run would find. *)
let run program options ~bin dir module_ ~answer =
  Sys.mkdir dir 0o755;
  let file = Filename.basename module_ and out = dir ^ ".said" in
  write (Filename.concat dir file) (read module_);
  let fd = Unix.openfile out [ O_WRONLY; O_CREAT; O_TRUNC ] 0o644 and null = Unix.openfile "/dev/null" [ O_RDONLY ] 0 in
  let path = bin ^ ":/usr/bin:/bin" in
  let env = Array.append [| "PATH=" ^ path; "STLA_SANY=" ^ answer |] (Array.of_list (List.filter (fun v -> not (String.starts_with ~prefix:"PATH=" v)) (Array.to_list (Unix.environment ())))) in
  let args = Array.of_list ((program :: options) @ [ file ]) in
  match Unix.fork () with
  | 0 ->
      Unix.chdir dir;
      Unix.dup2 null Unix.stdin; Unix.dup2 fd Unix.stdout; Unix.dup2 fd Unix.stderr;
      ignore (Unix.alarm 120);
      (try Unix.execve program args env with _ -> Unix._exit 127)
  | pid ->
      Unix.close fd; Unix.close null;
      let _, status = Unix.waitpid [] pid in
      (match status with WEXITED n -> Printf.sprintf "exit %d" n | WSIGNALED n | WSTOPPED n -> Printf.sprintf "signal %d" n), clean (read out)

let () =
  if Filename.basename Sys.argv.(0) = "java" then begin
    set_binary_mode_out stdout true;
    print_string (read (Sys.getenv "STLA_SANY"));
    exit 0
  end;
  let jobs = ref 4 and seed = ref 1 and count = ref 200 and work = ref "sany_answers.out" in
  let rec options = function
    | "-j" :: n :: l -> jobs := int_of_string n; options l | "-s" :: n :: l -> seed := int_of_string n; options l
    | "-n" :: n :: l -> count := int_of_string n; options l | "-w" :: d :: l -> work := d; options l
    | l -> l
  in
  match options (List.tl (Array.to_list Sys.argv)) with
  | reference :: port :: java :: rest when List.mem "--" rest ->
      let rec split acc = function "--" :: l -> List.rev acc, l | x :: l -> split (x :: acc) l | [] -> assert false in
      let options, files = split [] rest in
      let files = Array.of_list (if files = [ "-" ] then In_channel.input_lines stdin else files) in
      let mkdir d = if not (Sys.file_exists d) then Sys.mkdir d 0o755 in
      let work = if Filename.is_relative !work then Filename.concat (Sys.getcwd ()) !work else !work in
      List.iter mkdir [ work; Filename.concat work "bin"; Filename.concat work "asked"; Filename.concat work "runs" ];
      let link = Filename.concat work "bin/java" in
      if Sys.file_exists link then Sys.remove link;
      Unix.symlink (Unix.readlink "/proc/self/exe") link;
      (* The real answers: a `java` that notes what the real one said. *)
      let ask i f =
        let answer = Filename.concat work (Printf.sprintf "asked/%d.xml" i) in
        if not (Sys.file_exists answer) then begin
          let d = Filename.concat work (Printf.sprintf "asked/%d" i) in
          mkdir d;
          write (Filename.concat d "java") (Printf.sprintf "#!/bin/sh\n%s \"$@\" | tee %s\n" (Filename.quote java) (Filename.quote answer));
          Unix.chmod (Filename.concat d "java") 0o755;
          let command = Printf.sprintf "cd %s && PATH=%s:/usr/bin:/bin %s --parser sany --noproving %s > /dev/null 2>&1" (Filename.quote (Filename.dirname f)) (Filename.quote d) (Filename.quote reference) (Filename.quote f) in
          ignore (Sys.command command)
        end;
        if Sys.file_exists answer && String.length (read answer) > 1000 then Some (f, answer) else None
      in
      let known = Array.of_list (List.filter_map Fun.id (Array.to_list (Array.mapi ask files))) in
      Printf.printf "%d modules, %d answers of SANY\n%!" (Array.length files) (Array.length known);
      let one i =
        let st = Random.State.make [| !seed; i |] in
        let f, answer = known.(rnd st (Array.length known)) in
        let s = ref (read answer) in
        if i > Array.length known then for _ = 0 to (match rnd st 6 with 0 -> 1 | _ -> 0) do s := damage st !s done
        else s := read (snd known.(i - 1));
        let f = if i > Array.length known then f else fst known.(i - 1) in
        let dir = Filename.concat work (Printf.sprintf "runs/%d" i) in
        ignore (Sys.command ("rm -rf " ^ Filename.quote dir));
        mkdir dir;
        let answer = Filename.concat dir "answer.xml" and bin = Filename.concat work "bin" in
        write answer !s;
        let a = run reference options ~bin (Filename.concat dir "reference") f ~answer in
        let b = run port options ~bin (Filename.concat dir "port") f ~answer in
        let refused = Str.string_match (Str.regexp "\\(.\\|\n\\)*Error parsing module") (snd a) 0 and shows = Str.string_match (Str.regexp "\\(.\\|\n\\)*conversion failure on") (snd a) 0 in
        if a = b then begin ignore (Sys.command ("rm -rf " ^ Filename.quote dir)); Printf.sprintf "same %b %b" refused shows end
        else Printf.sprintf "differ %d: %s, %s with the reference, %s with the port" i f (fst a) (fst b)
      in
      (* Each of the processes takes every so many of them. *)
      let results =
        List.init !jobs (fun j ->
            let r, w = Unix.pipe ~cloexec:true () in
            match Unix.fork () with
            | 0 ->
                let oc = Unix.out_channel_of_descr w in
                for i = 1 to !count do if i mod !jobs = j then (output_string oc (one i ^ "\n"); flush oc) done;
                close_out oc; Unix._exit 0
            | _ -> Unix.close w; Unix.in_channel_of_descr r)
        |> List.concat_map In_channel.input_lines
      in
      let n p = List.length (List.filter p results) in
      let differ = List.filter (String.starts_with ~prefix:"differ") results in
      List.iteri (fun i s -> if i < 20 then print_endline s) differ;
      Printf.printf "%d answers: %d the same, %d differ, %d without a result; refused: %d, of these with a part of the answer in the message: %d\n" !count (n (String.starts_with ~prefix:"same")) (List.length differ)
        (!count - List.length results) (n (String.starts_with ~prefix:"same true")) (n (( = ) "same true true"));
      if differ <> [] || List.length results < !count then exit 1
  | _ -> prerr_endline "sany_answers [-j JOBS] [-s SEED] [-n COUNT] [-w DIR] REFERENCE PORT JAVA OPTIONS... -- FILES..."; exit 2
