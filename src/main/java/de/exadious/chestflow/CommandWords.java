package de.exadious.chestflow;

import java.util.*;
import java.util.function.Predicate;

/** Parse quoted command words and resolve an unambiguous split of two network names. */
final class CommandWords {
    private CommandWords(){}
    static String[] quoted(String[] input){
        ArrayList<String> words=new ArrayList<>();StringBuilder word=new StringBuilder();boolean quote=false;
        String line=String.join(" ",input);
        for(int i=0;i<line.length();i++){
            char ch=line.charAt(i);
            if(ch=='"'){quote=!quote;continue;}
            if(Character.isWhitespace(ch)&&!quote){if(!word.isEmpty()){words.add(word.toString());word.setLength(0);}}
            else word.append(ch);
        }
        if(quote)throw new IllegalArgumentException("Unclosed quotation mark");
        if(!word.isEmpty())words.add(word.toString());return words.toArray(String[]::new);
    }
    static String join(String[] args,int start,int stop){return String.join(" ",Arrays.copyOfRange(args,start,stop));}
    record Rename(String oldName,String newName){}
    static Rename rename(String[] args,Predicate<String> existing){
        if(args.length<3)throw new IllegalArgumentException("Use rename \"old name\" \"new name\" or rename old name -> new name");
        int arrow=-1;
        for(int i=1;i<args.length;i++)if(args[i].equals("->")){if(arrow>=0)throw new IllegalArgumentException("Use one -> separator");arrow=i;}
        if(arrow>=0){
            if(arrow==1||arrow==args.length-1)throw new IllegalArgumentException("Both old and new names are required");
            return new Rename(join(args,1,arrow),join(args,arrow+1,args.length));
        }
        // Quoted multiword old names are one argument, and need no heuristic.
        if(args[1].contains(" "))return new Rename(args[1],join(args,2,args.length));
        Rename choice=null;
        for(int i=2;i<args.length;i++){
            String old=join(args,1,i);
            if(!existing.test(old))continue;
            if(choice!=null)throw new IllegalArgumentException("Ambiguous network name. Quote the old name or use ->.");
            choice=new Rename(old,join(args,i,args.length));
        }
        if(choice==null)throw new IllegalArgumentException("Network not found or not accessible");
        return choice;
    }
}
