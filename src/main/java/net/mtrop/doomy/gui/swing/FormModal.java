/*******************************************************************************
 * Copyright (c) 2019-2025 Matt Tropiano
 * This program and the accompanying materials are made available under
 * the terms of the MIT License, which accompanies this distribution.
 ******************************************************************************/
package net.mtrop.doomy.gui.swing;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import net.mtrop.doomy.struct.swing.ModalFactory;
import net.mtrop.doomy.struct.swing.ModalFactory.Modal;
import net.mtrop.doomy.struct.swing.ModalFactory.ModalChoice;

/** Sizes the creation forms to their controls and the owner's usable screen. */
final class FormModal
{
	static int labelWidth(int minimum, String ... labels)
	{
		for (String text : labels)
			minimum = Math.max(minimum, new JLabel(text).getPreferredSize().width);
		return minimum;
	}

	static void sizeForm(JComponent form)
	{
		Dimension size = form.getPreferredSize();
		// Empty text fields request almost no width.
		size.width = Math.max(350, size.width + form.getFontMetrics(form.getFont()).charWidth('m') * 10);
		form.setPreferredSize(size);
	}

	static Boolean open(Container owner, String title, JComponent form, ModalChoice<Boolean> accept, ModalChoice<Boolean> cancel)
	{
		sizeForm(form);
		Modal<Boolean> dialog = ModalFactory.modal(owner, title, form, accept, cancel);
		// Include the choices so even a button row wider than the screen is reachable.
		JScrollPane scroll = new JScrollPane(dialog.getContentPane());
		scroll.setBorder(null);
		scroll.getVerticalScrollBar().setUnitIncrement(form.getFont().getSize());
		followFocus(scroll.getViewport().getView(), scroll);
		dialog.setContentPane(scroll);
		dialog.setMinimumSize(null);
		dialog.setResizable(true);
		dialog.pack();

		GraphicsConfiguration screen = owner.getGraphicsConfiguration();
		Rectangle bounds = screen.getBounds();
		Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(screen);
		dialog.setSize(
			Math.min(dialog.getWidth(), bounds.width - insets.left - insets.right),
			Math.min(dialog.getHeight(), bounds.height - insets.top - insets.bottom)
		);
		dialog.setLocationRelativeTo(owner);
		return dialog.openThenDispose();
	}

	private static void followFocus(Component component, JScrollPane scroll)
	{
		component.addFocusListener(new FocusAdapter()
		{
			@Override
			public void focusGained(FocusEvent event)
			{
				Component field = event.getComponent();
				Rectangle bounds = SwingUtilities.convertRectangle(field.getParent(), field.getBounds(), scroll.getViewport());
				scroll.getViewport().scrollRectToVisible(bounds);
			}
		});
		if (component instanceof Container)
			for (Component child : ((Container)component).getComponents())
				followFocus(child, scroll);
	}
}
