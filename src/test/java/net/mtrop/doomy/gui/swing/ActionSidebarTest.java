/*******************************************************************************
 * Copyright (c) 2019-2026 Matt Tropiano
 * This program and the accompanying materials are made available under
 * the terms of the MIT License, which accompanies this distribution.
 ******************************************************************************/
package net.mtrop.doomy.gui.swing;

import com.sun.net.httpserver.HttpServer;
import net.mtrop.doomy.DoomyEnvironment;
import net.mtrop.doomy.managers.ConfigManager;
import net.mtrop.doomy.managers.LanguageManager;

import com.formdev.flatlaf.FlatLightLaf;

import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Exercises the real action panels in a Swing window (a virtual display works). Run this
 * main class with DOOMY_PATH pointing at a new temporary directory containing
 * an empty portable.txt file (not an existing Doomy installation).
 */
public final class ActionSidebarTest
{
	private static final List<String> failures = new ArrayList<>();

	public static void main(String[] args) throws Exception
	{
		String root = System.getenv("DOOMY_PATH");
		if (root == null || !new File(root, "portable.txt").isFile()
			|| new File(DoomyEnvironment.getDatabasePath()).exists())
			throw new IllegalArgumentException("Use a fresh, temporary portable Doomy environment for this test.");

		// Avoid contacting the live idGames service.
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", (exchange) -> {
			byte[] response = "{\"content\":{\"status\":\"true\"}}".getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, response.length);
			try (java.io.OutputStream out = exchange.getResponseBody())
			{
				out.write(response);
			}
		});
		server.start();
		try
		{
			ConfigManager.get().setValue(ConfigManager.SETTING_IDGAMES_API_URL,
				"http://127.0.0.1:" + server.getAddress().getPort() + "/");
			FlatLightLaf.setup();
			SwingUtilities.invokeAndWait(() -> {
				checkFont(13, 720, 480, args);
				checkFont(28, 900, 500, args);
				checkFont(42, 1280, 800, args);
			});
		}
		finally
		{
			server.stop(0);
		}

		if (!failures.isEmpty())
			throw new AssertionError(String.join("\n", failures));
		System.out.println("Passed action sidebar checks at 13, 28 and 42 pt in all five tabs.");
	}

	private static void checkFont(int size, int width, int height, String[] args)
	{
		UIManager.put("defaultFont", new Font(Font.DIALOG, Font.PLAIN, size));
		LanguageManager language = LanguageManager.get();
		check("preset-" + size, new PresetTableControlPanel(), width, height, args,
			language.getText("preset.create"), language.getText("preset.remove"),
			language.getText("preset.open"), language.getText("preset.cleanup"), language.getHTML("preset.launch"), "\u25bc");
		check("engine-" + size, new EngineTableControlPanel(), width, height, args,
			language.getText("engine.open"), language.getText("engine.setup"), language.getText("engine.add"),
			language.getText("engine.rename"), language.getText("engine.copy"), language.getText("engine.edit"),
			language.getText("engine.remove"));
		check("iwads-" + size, new IwadTableControlPanel(), width, height, args,
			language.getText("iwads.open"), language.getText("iwads.add"), language.getText("iwads.rename"),
			language.getText("iwads.remove"), language.getText("iwads.scan"), language.getText("iwads.cleanup"));
		check("wads-" + size, new WadTableControlPanel(), width, height, args,
			language.getText("wads.open"), language.getText("wads.add"), language.getText("wads.text"),
			language.getText("wads.rename"), language.getText("wads.remove"), language.getText("wads.scan"),
			language.getText("wads.cleanup"));
		check("idgames-" + size, new IdGamesSearchControlPanel(), width, height, args,
			language.getText("idgames.fileinfo"), language.getText("idgames.download"));
	}

	private static void check(String name, JPanel panel, int width, int height, String[] args, String ... labels)
	{
		JFrame frame = new JFrame(name);
		frame.setUndecorated(true);
		frame.setContentPane(panel);
		frame.setSize(width, height);
		frame.setVisible(true);
		try
		{
			frame.validate();
			List<JButton> buttons = new ArrayList<>();
			collectButtons(panel, buttons);
			JSplitPane split = null;
			int sidebarWidth = 0;
			for (String label : labels)
			{
				JButton button = buttons.stream().filter(b -> label.equals(b.getText())).findFirst().orElse(null);
				if (button == null)
				{
					failures.add(name + ": action missing: " + label);
					continue;
				}
				if (button.getWidth() < button.getPreferredSize().width)
					failures.add(name + ": " + label + " clipped (" + button.getWidth() + " < " + button.getPreferredSize().width + ")");
				if (button.getToolTipText() == null || button.getToolTipText().trim().isEmpty())
					failures.add(name + ": missing tooltip for " + label);
				JSplitPane ancestor = (JSplitPane)SwingUtilities.getAncestorOfClass(JSplitPane.class, button);
				if (ancestor == null || (split != null && ancestor != split))
					failures.add(name + ": action doesn't share a resizable sidebar: " + label);
				else
					split = ancestor;
			}
			if (args.length > 0)
			{
				BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
				java.awt.Graphics2D graphics = image.createGraphics();
				panel.printAll(graphics);
				graphics.dispose();
				try { ImageIO.write(image, "png", new File(args[0], name + ".png")); }
				catch (java.io.IOException e) { throw new IllegalStateException(e); }
			}
			if (split != null)
			{
				sidebarWidth = split.getRightComponent().getWidth();
				int oldDivider = split.getWidth() - sidebarWidth - split.getDividerSize();
				split.setDividerLocation(oldDivider - 40);
				frame.validate();
				if (split.getRightComponent().getWidth() <= sidebarWidth)
					failures.add(name + ": sidebar cannot widen when divider moves");
				int widenedWidth = split.getRightComponent().getWidth();
				frame.setSize(width + 100, height);
				frame.validate();
				int resizedWidth = split.getRightComponent().getWidth();
				if (Math.abs(resizedWidth - widenedWidth) > 1)
					failures.add(name + ": resizing the window changes the selected sidebar width (" + widenedWidth + " -> " + resizedWidth + ")");
			}
			System.out.println(name + ": checked " + labels.length + " actions; sidebar width " + sidebarWidth);
		}
		finally
		{
			frame.dispose();
		}
	}

	private static void collectButtons(Component component, List<JButton> buttons)
	{
		if (!component.isVisible())
			return;
		if (component instanceof JButton)
			buttons.add((JButton)component);
		if (component instanceof Container)
			for (Component child : ((Container)component).getComponents())
				collectButtons(child, buttons);
	}

}
