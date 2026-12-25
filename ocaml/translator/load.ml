(* Reads the typed trees that the compiler left in .cmt and .cmti files. *)

open Cmt_format

type source = {
  uname : string;  (** full name of the compilation unit, [Stdlib__List] *)
  space : string;  (** namespace of the program, empty for libraries *)
  short : string;  (** name in Blood, [List] *)
  out : string;  (** the file to write *)
  origin : string;  (** the source file, as the header names it *)
  library : bool;  (** only what the programs use is written *)
  tree : binary_annots;
  imports : string list;  (** the units that the compiler had read when it was done with this one *)
  text : string;  (** the source *)
  comments : (string * Location.t) array;
  taken : bool array;  (** comments that were written *)
}

let read file =
  match Cmt_format.read file with
  | _, Some c -> c
  | _ -> failwith (file ^ " has no typed tree")
  | exception e -> failwith (file ^ ": " ^ Printexc.to_string e)

let envs : (Env.summary, Env.t) Hashtbl.t = Hashtbl.create 1000

(** The environments in the files are only outlines. *)
let env e =
  try Envaux.env_of_only_summary e
  with Envaux.Error (Envaux.Module_not_found p) -> failwith ("no directory in programs.txt has the module " ^ Path.name p)

let set_path dirs =
  Load_path.init ~auto_include:Load_path.no_auto_include ~visible:dirs ~hidden:[];
  Env.reset_cache ();
  Envaux.reset_cache ();
  Hashtbl.reset envs

let read_file f = In_channel.with_open_bin f In_channel.input_all

(** The unit that the compiler is at: it does not find a module with the name of that one, and remembers that it did not. *)
let at name = Env.set_current_unit (Unit_info.make ~check_modname:false ~source_file:(name ^ ".ml") Unit_info.Impl name)

(** Types a source file of our own, which stands for a unit of the original. *)
let typed file uname =
  let b = Lexing.from_string (read_file file) in
  Location.init b (Filename.basename file);
  let ast = Parse.implementation b in
  Clflags.dont_write_files := true;
  Clflags.nopervasives := false;
  let info = Unit_info.make ~check_modname:false ~source_file:file Unit_info.Impl (Filename.concat (Filename.dirname file) (String.uncapitalize_ascii uname)) in
  Env.set_current_unit info;
  match Typemod.type_implementation info (Typemod.initial_env ~loc:Location.none ~initially_opened_module:(Some "Stdlib") ~open_implicit_modules:[]) ast with
  | t -> at "Nothing"; Implementation t.structure
  | exception e -> Location.report_exception Format.err_formatter e; failwith (file ^ " cannot be typed")

(** The comments of a source file. The compiler does not keep them if a preprocessor ran. *)
let comments_of name text =
  let b = Lexing.from_string text in
  Location.init b name;
  Lexer.init ();
  (try while Lexer.token b <> Parser.EOF do () done with _ -> ());
  Array.of_list (Lexer.comments ())
