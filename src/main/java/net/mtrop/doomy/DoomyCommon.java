/*******************************************************************************
 * Copyright (c) 2019-2025 Matt Tropiano
 * This program and the accompanying materials are made available under 
 * the terms of the MIT License, which accompanies this distribution.
 ******************************************************************************/
package net.mtrop.doomy;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileFilter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import net.mtrop.doomy.struct.ProcessCallable;
import net.mtrop.doomy.struct.util.OSUtils;
import net.mtrop.doomy.struct.util.ObjectUtils;

/**
 * Common class.
 * @author Matthew Tropiano
 */
public final class DoomyCommon
{

	/** Version number. */
	private static Map<String, String> VERSION_MAP = new HashMap<>();

	/**
	 * Gets the embedded version string for a tool name.
	 * If there is no embedded version, this returns "SNAPSHOT".
	 * @param name the name of the tool. 
	 * @return the version string or "SNAPSHOT"
	 */
	public static String getVersionString(String name)
	{
		if (VERSION_MAP.containsKey(name))
			return VERSION_MAP.get(name);
		
		String out = null;
		try (InputStream in = openResource("net/mtrop/doomy/" + name + ".version")) {
			if (in != null)
				VERSION_MAP.put(name, out = getTextualContents(in, "UTF-8").trim());
		} catch (IOException e) {
			/* Do nothing. */
		}
		
		return out != null ? out : "SNAPSHOT";
	}

	/**
	 * Opens an {@link InputStream} to a resource using the current thread's {@link ClassLoader}.
	 * @param pathString the resource pathname.
	 * @return an open {@link InputStream} for reading the resource or null if not found.
	 * @see ClassLoader#getResourceAsStream(String)
	 */
	private static InputStream openResource(String pathString)
	{
		return Thread.currentThread().getContextClassLoader().getResourceAsStream(pathString);
	}

	/**
	 * Retrieves the textual contents of a stream.
	 * @param in the input stream to use.
	 * @param encoding name of the encoding type.
	 * @return a contiguous string (including newline characters) of the stream's contents.
	 * @throws IOException if the read cannot be done.
	 */
	private static String getTextualContents(InputStream in, String encoding) throws IOException
	{
		StringBuilder sb = new StringBuilder();
		
		BufferedReader br = new BufferedReader(new InputStreamReader(in, encoding));
		String line;
		while ((line = br.readLine()) != null)
		{
			sb.append(line);
			sb.append('\n');
		}
		br.close();
		return sb.toString();
	}

	/**
	 * Checks if the input is not null.
	 * @param object the input.
	 * @throws IllegalArgumentException if object is null.
	 */
	public static void checkNotNull(Object object)
	{
		if (object == null)
			throw new IllegalArgumentException("Object should not have been null.");
	}
	
	/**
	 * Checks if the input is not empty.
	 * @param object the input.
	 * @throws IllegalArgumentException if object is empty.
	 */
	public static void checkNotEmpty(Object object)
	{
		if (ObjectUtils.isEmpty(object))
			throw new IllegalArgumentException("Object should not have been empty.");
	}

	/**
	 * Creates a Java process callable using some common Java options.
	 * @param mainClass the class.
	 * @return the new process callable.
	 */
	public static ProcessCallable spawnJava(Class<?> mainClass)
	{
		return ProcessCallable.java(mainClass, "-Xms32M", "-Xmx4G");
	}
	
	/**
	 * Opens the system explorer/finder to highlight a file.
	 * @param target the target file to open.
	 * @return true if the command succeeded, false if not.
	 */
	public static boolean openInSystemBrowser(File target)
	{
		ProcessCallable pc = 
			OSUtils.isWindows() ? ProcessCallable.create("explorer.exe", "/select,"+target.getAbsolutePath()) :
			OSUtils.isOSX() ? ProcessCallable.create("open", target.getAbsoluteFile().getParent()) :
			null;
		
		if (pc == null)
			return false;

		try {
			pc.exec();
		} catch (IOException e) {
			return false;
		}
		return true;
	}
	
	/**
	 * Prints the splash.
	 * @param handler the handler to use. 
	 * @param version the version string to print.
	 */
	public static void splash(IOHandler handler, String version)
	{
		handler.outln("Doomy v" + version + " by Matt Tropiano");
	}

	/**
	 * Parses an input line into a Deque of tokens.
	 * @param input the input string.
	 * @return a Deque of String tokens.
	 */
	public static Deque<String> parseInput(String input)
	{
		Deque<String> out = new LinkedList<>();
		
		final int STATE_START = 0;
		final int STATE_TOKEN = 1;
		final int STATE_INDQUOTE = 2;
		final int STATE_INSQUOTE = 3;
		int state = STATE_START;
		StringBuilder sb = new StringBuilder();
		
		for (int i = 0; i < input.length(); i++)
		{
			char c = input.charAt(i);
			switch (state)
			{
				default:
					throw new RuntimeException("Bad state.");
				case STATE_START:
				{
					if (c == '\'')
					{
						state = STATE_INSQUOTE;
					}
					else if (c == '"')
					{
						state = STATE_INDQUOTE;
					}
					else if (!Character.isWhitespace(c))
					{
						state = STATE_TOKEN;
						sb.append(c);
					}
				}
				break;
				
				case STATE_TOKEN:
				{
					if (Character.isWhitespace(c))
					{
						state = STATE_START;
						out.add(sb.toString());
						sb.delete(0, sb.length());
					}
					else
					{
						sb.append(c);
					}
				}
				break;
				
				case STATE_INSQUOTE:
				{
					if (c == '\'')
					{
						state = STATE_START;
						out.add(sb.toString());
						sb.delete(0, sb.length());
					}
					else
					{
						sb.append(c);
					}
				}
				break;
	
				case STATE_INDQUOTE:
				{
					if (c == '"')
					{
						state = STATE_START;
						out.add(sb.toString());
						sb.delete(0, sb.length());
					}
					else
					{
						sb.append(c);
					}
				}
				break;
			}
		}
		
		if (sb.length() != 0)
			out.add(sb.toString());
		
		return out;
	}

	/**
	 * Scans a directory of files and calls the provided consumer per file.
	 * @param startDir the starting directory.
	 * @param recurse if true, recurse through subdirectories.
	 * @param filter the file filter for accepted files.
	 * @param onFile the consumer to call per accepted file.
	 */
	public static void scanAndListen(File startDir, boolean recurse, FileFilter filter, Consumer<File> onFile)
	{
		Deque<File> fileQueue = new LinkedList<>();
		
		for (File f : startDir.listFiles(filter))
			fileQueue.add(f);

		while (!fileQueue.isEmpty())
		{
			File file = fileQueue.pollFirst();
			if (file.isDirectory())
			{
				if (recurse)
				{
					for (File f : file.listFiles(filter))
						fileQueue.add(f);
				}
				continue;
			}
			
			onFile.accept(file);
		}
	}

	/**
	 * Prints the usage.
	 * @param handler the handler to use.
	 */
	public static void usage(IOHandler handler)
	{
		handler.outln("Usage: doomy version");
		handler.outln("       doomy help");
		handler.outln("       doomy [preset]");
		handler.outln("       doomy [engine] [iwad] [wads]");
	}

	/**
	 * Prints out to a fixed-width medium, line wrapping at word breaks.
	 * @param handler the handler to use.
	 * @param width the width of the line in characters.
	 * @param indent the offset of the subsequent lines after the first break.
	 * @param message the output message.
	 */
	public static void wrapPrint(IOHandler handler, final int width, final int indent, Object message)
	{
		final String output = String.valueOf(message);
		final StringBuilder line = new StringBuilder();
		final StringBuilder word = new StringBuilder();
		final AtomicBoolean wordFlushed = new AtomicBoolean(false);
		
		final Runnable LINE_FLUSH = () -> 
		{
			handler.outln(line.toString());
			line.delete(0, line.length());
			int x = indent;
			while (x-- > 0)
				line.append(' ');
			wordFlushed.set(false);
		};

		final Runnable WORD_FLUSH = () -> 
		{
			if (word.length() + line.length() > width + 1)
				LINE_FLUSH.run();
			line.append(word.toString());
			word.delete(0, word.length());
			wordFlushed.set(true);
		};
		
		int i = 0;
		while (i < output.length())
		{
			char c = output.charAt(i++);
			
			if (c == '\n')
				LINE_FLUSH.run();
			else if (Character.isWhitespace(c))
			{
				WORD_FLUSH.run();
				line.append(' ');
			}
			else 
			{
				if (word.length() + line.length() + 1 >= width)
					LINE_FLUSH.run();
				word.append(c);
				if (c == '-')
					WORD_FLUSH.run();
			}
		}

		if (word.length() > 0)
			WORD_FLUSH.run();
		
		if (line.length() > 0)
			LINE_FLUSH.run();
	}
	
	/**
	 * Prints the help.
	 * @param handler the handler to use.
	 * @param commandName the command name to filter the output.
	 */
	public static void help(IOHandler handler, String commandName)
	{
	    wrapPrint(handler, 80, 40,     "doomy                                   Print version splash and basic help.");
		handler.outln();
		if (commandName == null || DoomyCommand.VERSION.equalsIgnoreCase(commandName))
		{
			wrapPrint(handler, 80, 40, "  version                               Print version.");
			handler.outln();
		}
		if (commandName == null || DoomyCommand.HELP.equalsIgnoreCase(commandName))
		{
			wrapPrint(handler, 80, 40, "  help                                  Print all of this help.");
			handler.outln();
		}
		if (commandName == null || DoomyCommand.ENV.equalsIgnoreCase(commandName))
		{
			wrapPrint(handler, 80, 40, "  env                                   Print environment paths that Doomy uses.");
			handler.outln();
		}
		if (commandName == null || DoomyCommand.CONFIG.equalsIgnoreCase(commandName))
		{
			wrapPrint(handler, 80, 40, "  config                                Print this subsection's help and terminate.");
			wrapPrint(handler, 80, 40, "    list                                Print Doomy's settings.");
			wrapPrint(handler, 80, 45, "      [phrase]                            ...that contain [phrase].");
			wrapPrint(handler, 80, 40, "    get [name]                          Prints the value of a Doomy setting called [name].");
			wrapPrint(handler, 80, 40, "    set [name] [value]                  Sets the value of a Doomy setting called [name] to [value].");
			wrapPrint(handler, 80, 40, "    remove [name]                       Removes a Doomy setting called [name].");
			handler.outln();
		}
		if (commandName == null || DoomyCommand.ENGINE.equalsIgnoreCase(commandName))
		{
			wrapPrint(handler, 80, 40, "  engine                                Print this subsection's help and terminate.");
			wrapPrint(handler, 80, 40, "    setup [name]                        Runs the engine's setup/settings program (if present).");
			wrapPrint(handler, 80, 40, "    add [name]                          Create a new engine profile named [name].");
			wrapPrint(handler, 80, 45, "      [template]                          ...by copying a template named [template].");
			wrapPrint(handler, 80, 40, "    copy [name] [engine]                Create a new engine profile named [name] by copying an engine named [engine].");
			wrapPrint(handler, 80, 40, "    remove [name]                       Remove an engine template named [name] (and confirm).");
			wrapPrint(handler, 80, 45, "      --quiet, -q                         ...and skip confirm.");
			wrapPrint(handler, 80, 40, "    rename [name1] [name2]              Changes an engine's name from [name1] to [name2].");
			wrapPrint(handler, 80, 40, "    list                                List all stored engine profiles.");
			wrapPrint(handler, 80, 45, "      [phrase]                            ...that contain [phrase].");
			wrapPrint(handler, 80, 40, "    config");
			wrapPrint(handler, 80, 40, "      list [name]                       Print engine profile [name]'s settings.");
			wrapPrint(handler, 80, 45, "        [phrase]                          ...that contain [phrase].");
			wrapPrint(handler, 80, 40, "      get [name] [setting]              Prints the value of setting called [setting] on the engine profile named [name].");
			wrapPrint(handler, 80, 40, "      set [name] [setting] [value]      Sets the value of setting called [setting] to [value] on the engine profile named [name].");
			wrapPrint(handler, 80, 40, "      remove [name] [setting]           Removes an engine template setting called [setting].");
			wrapPrint(handler, 80, 40, "    plan");
			wrapPrint(handler, 80, 40, "      [name]                            Prints engine execution plan info and setting names.");
			wrapPrint(handler, 80, 40, "      set [name] [setting] [value]      Sets the value of an execution plan setting.");
			wrapPrint(handler, 80, 40, "    template");
			wrapPrint(handler, 80, 40, "      list                              List all stored engine templates.");
			wrapPrint(handler, 80, 45, "        [phrase]                          ...that contain [phrase].");
			wrapPrint(handler, 80, 40, "      add [name]                        Create a new engine profile template named [name].");
			wrapPrint(handler, 80, 45, "        [template]                        ...by copying a template named [template].");
			wrapPrint(handler, 80, 40, "      remove [name]                     Remove the engine profile template named [name].");
			wrapPrint(handler, 80, 45, "        --quiet, -q                       ...and skip confirm.");
			wrapPrint(handler, 80, 40, "      config");
			wrapPrint(handler, 80, 40, "        list [name]                     Print engine profile [name]'s settings.");
			wrapPrint(handler, 80, 45, "          [phrase]                        ...that contain [phrase].");
			wrapPrint(handler, 80, 40, "        get [name] [setting]            Prints the value of setting called [setting] on the engine profile named [name].");
			wrapPrint(handler, 80, 40, "        set [name] [setting] [value]    Sets the value of setting called [setting] to [value] on the engine profile named [name].");
			wrapPrint(handler, 80, 40, "        remove [name] [setting]         Removes an engine template setting called [setting].");
			handler.outln();
		}
		if (commandName == null || DoomyCommand.IWAD.equalsIgnoreCase(commandName))
		{
			wrapPrint(handler, 80, 40, "  iwad                                  Print this subsection's help and terminate.");
			wrapPrint(handler, 80, 40, "    list                                List all known IWADs.");
			wrapPrint(handler, 80, 45, "      [phrase]                            ...that contain [phrase].");
			wrapPrint(handler, 80, 40, "    add [name] [path]                   Add an IWAD by name [name] and its path at [path].");
			wrapPrint(handler, 80, 40, "    remove [name]                       Remove an IWAD by name.");
			wrapPrint(handler, 80, 45, "      --quiet, -q                         ...and skip confirm.");
			wrapPrint(handler, 80, 40, "    clean                               Removes all IWADs with obsolete/missing paths.");
			wrapPrint(handler, 80, 45, "      --quiet, -q                         ...and skip confirm.");
			wrapPrint(handler, 80, 40, "    rename [name1] [name2]              Changes an alias from IWAD [name1] to [name2].");
			wrapPrint(handler, 80, 40, "    get [name]                          Print the path of the IWAD named [name].");
			wrapPrint(handler, 80, 40, "    set [name] [path]                   Change the path of the IWAD named [name] to [path].");
			wrapPrint(handler, 80, 40, "    scan [path]                         Adds all IWADs in directory [path] (can be WAD/PK3/PKE/PK7/IPK3/IPK7/IWAD). Filename becomes [name].");
			wrapPrint(handler, 80, 45, "      --recurse, -r                       ...and search recursively from [path].");
			wrapPrint(handler, 80, 45, "      --prefix, -p [string]               ...and prepend [string] to each WAD entry name.");
			wrapPrint(handler, 80, 45, "      --force-add-existing                ...and update the names of known paths (otherwise, this does not add existing).");
			handler.outln();
		}
		if (commandName == null || DoomyCommand.WAD.equalsIgnoreCase(commandName))
		{
			wrapPrint(handler, 80, 40, "  wad                                   Print this subsection's help and terminate.");
			wrapPrint(handler, 80, 40, "    list                                List cached/downloaded WADs.");
			wrapPrint(handler, 80, 45, "      [phrase]                            ...that contains [phrase] (wildcard is *).");
			wrapPrint(handler, 80, 40, "    add [name] [path]                   Add a WAD alias for a WAD named [name] for [path] (can be a zip archive).");
			wrapPrint(handler, 80, 40, "    remove [name]                       Remove a WAD alias for a WAD named [name] for [path].");
			wrapPrint(handler, 80, 45, "      --quiet, -q                         ...and skip confirm.");
			wrapPrint(handler, 80, 45, "      --file                              ...and also remove the stored file.");
			wrapPrint(handler, 80, 40, "    clean                               Removes all WADs with obsolete/missing paths.");
			wrapPrint(handler, 80, 45, "      --quiet, -q                         ...and skip confirm.");
			wrapPrint(handler, 80, 40, "    rename [name1] [name2]              Changes an alias from WAD [name1] to [name2].");
			wrapPrint(handler, 80, 40, "    get [name]                          Print the path of the WAD named [name].");
			wrapPrint(handler, 80, 40, "    set [name] [path]                   Change the path of the WAD named [name] to [path].");
			wrapPrint(handler, 80, 40, "    scan [path]                         Adds all WADs in directory [path] (can be WAD/PKE/PK3/PK7/ZIPs). Filename becomes [name].");
			wrapPrint(handler, 80, 45, "      --recurse, -r                       ...and search recursively from [path].");
			wrapPrint(handler, 80, 45, "      --prefix, -p [string]               ...and prepend [string] to each WAD entry name.");
			wrapPrint(handler, 80, 45, "      --force-add-existing                ...and update the names of known paths (otherwise, this does not add existing).");
			wrapPrint(handler, 80, 40, "    text [name]                         Dumps the WAD's text entry, if any (searches same directory for FILENAME.TXT or inside archive).");
			handler.outln();
		}
		if (commandName == null || DoomyCommand.PRESET.equalsIgnoreCase(commandName))
		{
			wrapPrint(handler, 80, 40, "  preset                                Print this subsection's help and terminate."); 
			wrapPrint(handler, 80, 40, "    list                                List all presets.");
			wrapPrint(handler, 80, 45, "      [phrase]                            ...whose name/hash contains [phrase].");
			wrapPrint(handler, 80, 40, "    rename [hash] [name]                Sets name [name] on a preset with hash [hash].");
			wrapPrint(handler, 80, 40, "    create [engine]                     Create preset, but don't run engine.");
			wrapPrint(handler, 80, 45, "      --wads, -w [wads...]                ...with these WADs (by name, dependency-expanded).");
			wrapPrint(handler, 80, 45, "      --iwad, -i [iwad]                   ...with IWAD name [iwad] (may not be required if specified in engine settings).");
			wrapPrint(handler, 80, 45, "      --name, -n [name]                   ...set to name [name].");
			wrapPrint(handler, 80, 45, "      -- [...]                            ...with these command line arguments.");
			wrapPrint(handler, 80, 40, "    remove                              Print this subsection's help and terminate.");
			wrapPrint(handler, 80, 40, "      [name]                            Remove preset named [name] (takes precedence, must confirm).");
			wrapPrint(handler, 80, 45, "        --quiet, -q                       ...and skip confirm.");
			wrapPrint(handler, 80, 40, "      [hash]                            Remove preset by hash [hash] (must be full, must confirm).");
			wrapPrint(handler, 80, 45, "        --quiet, -q                       ...and skip confirm.");
			wrapPrint(handler, 80, 40, "    info                                Print this subsection's help and terminate.");
			wrapPrint(handler, 80, 40, "      [name]                            Get preset named [name] and list info (takes precedence).");
			wrapPrint(handler, 80, 40, "      [hash]                            Get preset hash [hash] and list info (can be starting partial, if unique enough).");
			wrapPrint(handler, 80, 40, "    run                                 Print this subsection's help and terminate.");
			wrapPrint(handler, 80, 40, "      [name]                            Run preset named [name] (takes precedence).");
			wrapPrint(handler, 80, 40, "      [hash]                            Run preset hash [hash] (can be starting partial, if unique enough).");
			wrapPrint(handler, 80, 40, "        --                              Send args verbatim after this token.");
			handler.outln();
		}
		if (commandName == null || DoomyCommand.RUN.equalsIgnoreCase(commandName))
		{
			wrapPrint(handler, 80, 40, "  run [engine]                          Run engine [engine]");
			wrapPrint(handler, 80, 45, "    --iwad, -i [iwad]                     ...with IWAD name [iwad] (may not be required if specified in engine settings).");
			wrapPrint(handler, 80, 45, "    --wads, -w [wads...]                  ...with these WADs (by name).");
			wrapPrint(handler, 80, 45, "    --name, -n [name]                     ...and assign the created preset [name].");
			wrapPrint(handler, 80, 40, "    --                                  Send (and store with preset) args verbatim after this token.");
			handler.outln();
		}
		if (commandName == null || DoomyCommand.IDGAMES.equalsIgnoreCase(commandName))
		{
			wrapPrint(handler, 80, 40, "  idgames                               Print this subsection's help and terminate.");
			wrapPrint(handler, 80, 40, "    ping                                Ping service.");
			wrapPrint(handler, 80, 40, "    about                               Display API \"About.\"");
			wrapPrint(handler, 80, 40, "    comic                               Return a Doom Comic quote (yes, it's a real call).");
			wrapPrint(handler, 80, 40, "    search                              Print this subsection's help and terminate.");
			wrapPrint(handler, 80, 40, "      file [phrase]                     Searches for filename named [phrase], return best matches up to amount.");
			wrapPrint(handler, 80, 40, "        --name, -n [name]               Specify new name, if downloaded.");
			wrapPrint(handler, 80, 40, "        --limit, -l [amount]            Set max results to [amount].");
			wrapPrint(handler, 80, 40, "        --download, -d [result]         Download the file at result position [result].");
			wrapPrint(handler, 80, 40, "        --text, -t [result]             Print text file of result [result].");
			wrapPrint(handler, 80, 40, "      title [phrase]                    Searches for title containing [phrase], return best matches up to amount.");
			wrapPrint(handler, 80, 40, "        --name, -n [name]               Specify new name, if downloaded.");
			wrapPrint(handler, 80, 40, "        --limit, -l [amount]            Set max results to [amount].");
			wrapPrint(handler, 80, 40, "        --download, -d [result]         Download the file at result position [result].");
			wrapPrint(handler, 80, 40, "        --text, -t [result]             Print text file of result [result].");
			wrapPrint(handler, 80, 40, "      author [phrase]                   Searches for author containing [phrase], return best matches up to amount.");
			wrapPrint(handler, 80, 40, "        --name, -n [name]               Specify new name, if downloaded.");
			wrapPrint(handler, 80, 40, "        --limit, -l [amount]            Set max results to [amount].");
			wrapPrint(handler, 80, 40, "        --download, -d [result]         Download the file at result position [result].");
			wrapPrint(handler, 80, 40, "        --text, -t [result]             Print text file of result [result].");
			wrapPrint(handler, 80, 40, "      text [phrase]                     Searches using text files containing [phrase], return best matches up to amount.");
			wrapPrint(handler, 80, 40, "        --name, -n [name]               Specify new name, if downloaded.");
			wrapPrint(handler, 80, 40, "        --limit, -l [amount]            Set max results to [amount].");
			wrapPrint(handler, 80, 40, "        --download, -d [result]         Download the file at result position [result].");
			wrapPrint(handler, 80, 40, "        --text, -t [result]             Print text file of result [result].");
			handler.outln();
		}
		/*
		if (commandName == null || DoomyCommand.DOOMFETCH.equalsIgnoreCase(commandName))
		{
			wrapPrint(handler, 80, 40, "  doomfetch                             Print this subsection's help and terminate.");
			wrapPrint(handler, 80, 40, "    drivers                             Print all available drivers.");
			wrapPrint(handler, 80, 40, "    [driver] [name]                     Search for package named [name] using driver [driver].");
			handler.outln();
		}
		*/
		if (commandName == null)
		{
			wrapPrint(handler, 80, 40, "  [preset]                              Run preset [preset] (takes precedence).");
			wrapPrint(handler, 80, 40, "    --                                  Send args verbatim after this token.");
			wrapPrint(handler, 80, 40, "  [engine]                              Run (and make a preset) from [engine].");
			wrapPrint(handler, 80, 45, "    [iwad]                                ...using IWAD [iwad].");
			wrapPrint(handler, 80, 45, "    [wads]                                ...using WADS [wads] (list).");
			wrapPrint(handler, 80, 45, "    --name, -n [name]                     ...and assign the created preset [name].");
			wrapPrint(handler, 80, 40, "    --                                  Send (and store with preset) args verbatim after this token.");
			handler.outln();
		}
	}
	
}
